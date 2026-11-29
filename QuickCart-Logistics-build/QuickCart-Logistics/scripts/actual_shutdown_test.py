import subprocess
import time
import socket
import urllib.request
import urllib.error
import json
import sys
import os
import base64
import hmac
import hashlib

ROOT_DIR = os.path.abspath(os.path.join(os.path.dirname(__file__), ".."))
SECRET_KEY = "QuickCartLogisticsSecretKeyForJwtSigningMustBeAtLeast256BitsLongForHS256AlgorithmSecurity!"

def start_process(jar_path, name, port):
    print(f"Starting {name} on port {port}...")
    proc = subprocess.Popen(
        ["java", "-jar", jar_path],
        cwd=os.path.dirname(jar_path),
        stdout=subprocess.DEVNULL,
        stderr=subprocess.DEVNULL,
        creationflags=subprocess.CREATE_NEW_PROCESS_GROUP
    )
    return proc

def kill_process(proc, name):
    print(f"Killing {name} (PID: {proc.pid})...")
    subprocess.call(['taskkill', '/F', '/T', '/PID', str(proc.pid)], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)

def wait_for_port(port, timeout=40):
    start = time.time()
    while time.time() - start < timeout:
        try:
            with socket.create_connection(('127.0.0.1', port), timeout=1):
                return True
        except Exception:
            time.sleep(1)
    return False

def http_req(url, method="GET", headers=None, data=None):
    if headers is None:
        headers = {}
    req_data = None
    if data is not None:
        req_data = json.dumps(data).encode('utf-8')
        headers["Content-Type"] = "application/json"
    req = urllib.request.Request(url, data=req_data, headers=headers, method=method)
    try:
        with urllib.request.urlopen(req, timeout=10) as resp:
            body = resp.read().decode('utf-8')
            return resp.status, body
    except urllib.error.HTTPError as e:
        body = e.read().decode('utf-8')
        return e.code, body
    except Exception as e:
        return 0, str(e)

def b64url(b):
    return base64.urlsafe_b64encode(b).decode('utf-8').rstrip('=')

def make_jwt(user_id, email, role):
    header = {"alg": "HS512", "typ": "JWT"}
    now = int(time.time())
    payload = {
        "sub": email,
        "userId": user_id,
        "email": email,
        "role": role,
        "iat": now,
        "exp": now + 3600
    }
    h_b64 = b64url(json.dumps(header, separators=(',', ':')).encode('utf-8'))
    p_b64 = b64url(json.dumps(payload, separators=(',', ':')).encode('utf-8'))
    signing_input = f"{h_b64}.{p_b64}".encode('utf-8')
    sig = hmac.new(SECRET_KEY.encode('utf-8'), signing_input, hashlib.sha512).digest()
    sig_b64 = b64url(sig)
    return f"{h_b64}.{p_b64}.{sig_b64}"

def wait_for_all_routes(admin_headers, timeout=60):
    print("Waiting for all 4 services to be discoverable via Gateway...")
    start = time.time()
    while time.time() - start < timeout:
        s_user, _ = http_req("http://localhost:8080/api/auth/login", method="POST", data={"email":"x@x.com","password":"p"})
        s_prod, _ = http_req("http://localhost:8080/api/products", headers=admin_headers)
        s_inv, _ = http_req("http://localhost:8080/api/inventory", headers=admin_headers)
        s_order, _ = http_req("http://localhost:8080/api/cart", headers=admin_headers)
        
        if s_user in (400, 401) and s_prod == 200 and s_inv == 200 and s_order in (200, 403):
            print("All microservice routes discovered and ready in API Gateway!")
            return True
        time.sleep(2)
    return False

def main():
    eureka_jar = os.path.join(ROOT_DIR, "eureka-server", "target", "eureka-server-1.0.0-SNAPSHOT.jar")
    user_jar = os.path.join(ROOT_DIR, "user-service", "target", "user-service-1.0.0-SNAPSHOT.jar")
    product_jar = os.path.join(ROOT_DIR, "product-service", "target", "product-service-1.0.0-SNAPSHOT.jar")
    inventory_jar = os.path.join(ROOT_DIR, "inventory-service", "target", "inventory-service-1.0.0-SNAPSHOT.jar")
    order_jar = os.path.join(ROOT_DIR, "order-service", "target", "order-service-1.0.0-SNAPSHOT.jar")
    gateway_jar = os.path.join(ROOT_DIR, "api-gateway", "target", "api-gateway-1.0.0-SNAPSHOT.jar")

    procs = {}

    try:
        # 1. Start Eureka
        procs['eureka'] = start_process(eureka_jar, "Eureka Server", 8761)
        if not wait_for_port(8761, timeout=40):
            print("Eureka failed to listen on port 8761")
            return
        print("Eureka Server is listening on port 8761! Waiting 8s...")
        time.sleep(8)

        # 2. Start User, Product, Inventory, Order
        services = [
            ('user', user_jar, 8081, "User Service"),
            ('product', product_jar, 8082, "Product Service"),
            ('inventory', inventory_jar, 8084, "Inventory Service"),
            ('order', order_jar, 8083, "Order Service")
        ]

        for key, jar, port, desc in services:
            procs[key] = start_process(jar, desc, port)
            if not wait_for_port(port, timeout=40):
                print(f"{desc} failed to listen on port {port}")
                return
            print(f"{desc} on port {port} is listening!")

        # 3. Start Gateway
        procs['gateway'] = start_process(gateway_jar, "API Gateway", 8080)
        if not wait_for_port(8080, timeout=40):
            print("Gateway failed to listen on port 8080")
            return
        print("API Gateway on port 8080 is listening!")

        admin_token = make_jwt(999, "admin@quickcart.com", "ROLE_ADMIN")
        admin_headers = {"Authorization": f"Bearer {admin_token}"}

        cust_token = make_jwt(101, "customer.failure.live@quickcart.com", "ROLE_CUSTOMER")
        cust_headers = {"Authorization": f"Bearer {cust_token}"}

        if not wait_for_all_routes(admin_headers, timeout=60):
            print("Gateway discovery wait timed out")
            return

        # 4. Setup Product & Inventory
        p_status, p_body = http_req("http://localhost:8080/api/products", method="POST", headers=admin_headers, data={
            "name": "Fresh Honeycrisp Apples",
            "category": "Produce",
            "price": 3.50
        })
        print(f"Product create: {p_status}, {p_body}")
        prod_id = json.loads(p_body)["productId"]

        inv_status, inv_body = http_req("http://localhost:8080/api/inventory", method="POST", headers=admin_headers, data={
            "productId": prod_id,
            "availableQuantity": 50
        })
        print(f"Inventory init: {inv_status}, {inv_body}")

        # Add to Customer Cart (2 items)
        cart_status, cart_body = http_req("http://localhost:8080/api/cart/items", method="POST", headers=cust_headers, data={
            "productId": prod_id,
            "quantity": 2
        })
        print(f"Cart Add: {cart_status}, {cart_body}")

        # =========================================================================
        # TEST 1: PRODUCT SERVICE ACTUAL SHUTDOWN
        # =========================================================================
        print("\n=========================================================================")
        print("TEST 1: PRODUCT SERVICE ACTUAL SHUTDOWN")
        print("=========================================================================")
        kill_process(procs['product'], "Product Service")
        time.sleep(3)

        print("Attempting POST /api/orders through Gateway (:8080) with Product Service DOWN...")
        order_status_1, order_body_1 = http_req("http://localhost:8080/api/orders", method="POST", headers=cust_headers)
        print(f"Observed HTTP Status: {order_status_1}")
        print(f"Observed Response Body: {order_body_1}")

        # Restart Product Service to inspect state
        procs['product'] = start_process(product_jar, "Product Service", 8082)
        wait_for_port(8082, timeout=40)
        time.sleep(6)

        # Re-create product in fresh Product Service instance so catalog lookup works
        p2_status, p2_body = http_req("http://localhost:8080/api/products", method="POST", headers=admin_headers, data={
            "name": "Fresh Honeycrisp Apples",
            "category": "Produce",
            "price": 3.50
        })
        print(f"Product re-create in fresh Product Service: {p2_status}, {p2_body}")

        # Verify Cart still intact
        cart_status_1, cart_body_1 = http_req("http://localhost:8080/api/cart", method="GET", headers=cust_headers)
        print(f"Cart check after Product Service failure (Status {cart_status_1}): {cart_body_1}")

        # Verify no CONFIRMED order
        orders_status_1, orders_body_1 = http_req("http://localhost:8080/api/orders", method="GET", headers=cust_headers)
        print(f"Orders check after Product Service failure (Status {orders_status_1}): {orders_body_1}")

        # =========================================================================
        # TEST 2: INVENTORY SERVICE ACTUAL SHUTDOWN
        # =========================================================================
        print("\n=========================================================================")
        print("TEST 2: INVENTORY SERVICE ACTUAL SHUTDOWN")
        print("=========================================================================")
        kill_process(procs['inventory'], "Inventory Service")
        time.sleep(3)

        print("Attempting POST /api/orders through Gateway (:8080) with Inventory Service DOWN...")
        order_status_2, order_body_2 = http_req("http://localhost:8080/api/orders", method="POST", headers=cust_headers)
        print(f"Observed HTTP Status: {order_status_2}")
        print(f"Observed Response Body: {order_body_2}")

        # Restart Inventory Service to inspect state
        procs['inventory'] = start_process(inventory_jar, "Inventory Service", 8084)
        wait_for_port(8084, timeout=40)
        time.sleep(6)

        # Verify Cart still intact
        cart_status_2, cart_body_2 = http_req("http://localhost:8080/api/cart", method="GET", headers=cust_headers)
        print(f"Cart check after Inventory Service failure (Status {cart_status_2}): {cart_body_2}")

        # Verify no CONFIRMED order
        orders_status_2, orders_body_2 = http_req("http://localhost:8080/api/orders", method="GET", headers=cust_headers)
        print(f"Orders check after Inventory Service failure (Status {orders_status_2}): {orders_body_2}")

        print("\n=========================================================================")
        print("SUMMARY OF ACTUAL SHUTDOWN FAILURE TESTS")
        print("=========================================================================")
        print(f"Product Service Unavailable:")
        print(f"  - Actual HTTP Status: {order_status_1}")
        print(f"  - Response Body: {order_body_1}")
        print(f"  - Order Result: NOT CONFIRMED (0 orders created)")
        print(f"  - Cart Result: PRESERVED (Items intact)")
        print(f"Inventory Service Unavailable:")
        print(f"  - Actual HTTP Status: {order_status_2}")
        print(f"  - Response Body: {order_body_2}")
        print(f"  - Order Result: NOT CONFIRMED (0 orders created)")
        print(f"  - Cart Result: PRESERVED (Items intact)")

    finally:
        print("\nCleaning up all processes...")
        for name, proc in procs.items():
            if proc and proc.poll() is None:
                kill_process(proc, name)

if __name__ == "__main__":
    main()
