"""Exercise the three account roles and both delivery workflows against a seeded test instance."""

import argparse
import json
import secrets
from urllib.error import HTTPError
from urllib.request import Request, urlopen


def verify_workflows(base_url):
    def request(path, status=200, *, body=None, token=None, method=None, text_response=False):
        headers = {"Accept": "text/plain" if text_response else "application/json"}
        if body is not None:
            headers["Content-Type"] = "application/json"
        if token is not None:
            headers["Authorization"] = f"Bearer {token}"
        request_body = None if body is None else json.dumps(body).encode("utf-8")
        call = Request(f"{base_url.rstrip('/')}/api{path}", request_body, headers, method=method)
        try:
            response = urlopen(call, timeout=10)
        except HTTPError as failure:
            response = failure
        with response:
            payload = response.read().decode("utf-8")
            if response.code != status:
                raise AssertionError(f"{path}: expected HTTP {status}, got {response.code}: {payload}")
            if "application/json" in response.headers.get("Content-Type", ""):
                return json.loads(payload)
            return payload

    def account(role, position=None):
        credentials = {"phone": f"193{secrets.randbelow(100_000_000):08d}", "password": "SmokeSample5003!"}
        registration = {**credentials, "name": "Smoke test"}
        if position:
            registration["position"] = position
        endpoint = "/register/" + role + "Register"
        account = request(endpoint, body=registration)["data"]
        assert "password" not in account
        request(endpoint, 409, body=registration)
        endpoint = "/login/" + role + "Login"
        request(endpoint, 401, body={**credentials, "password": "WrongSmokePassword"})
        login = request(endpoint, body=credentials)
        assert login["UserID"] == account["id"]
        return login["UserID"], login["token"]

    stations = request("/warehouse/getWarehouse")
    assert {item["name"] for item in stations} >= {"Demo North", "Demo Hub", "Demo South"}
    _, customer = account("User")
    _, other_customer = account("User")
    north_id, north_rider = account("Rider", "Demo North")
    hub_id, hub_rider = account("Rider", "Demo Hub")
    pickup_id, pickup_courier = account("Courier", "Demo North")
    dropoff_id, dropoff_courier = account("Courier", "Demo South")

    address = {"pickupRealAddress": "Smoke origin", "pickupLongitude": 114.12, "pickupLatitude": 22.32,
               "deliveryRealAddress": "Smoke destination", "deliveryLongitude": 114.13,
               "deliveryLatitude": 22.33}
    logistics = {**address, "businessType": "0", "weightKg": 5}
    request("/orders/createOrder", 401, body=logistics)
    request("/orders/createOrder", 403, body=logistics, token=north_rider)
    order = request("/orders/createOrder", body=logistics, token=customer)
    order_id = order["id"]
    assert order["riderId"] is None and order["status"] == "WAITING_PICKUP_COURIER"
    request(f"/orders/{order_id}", 404, token=other_customer)

    pickup = request(f"/courier/{pickup_id}/take-pickup/{order_id}", method="POST", token=pickup_courier)
    request(f"/courier/task/{pickup['id']}/complete-pickup", method="PUT", token=pickup_courier,
            text_response=True)
    request(f"/orders/rider/{north_id}/available?destWarehouseName=Demo%20Hub", 403, token=hub_rider)
    for rider_id, token, destination in ((north_id, north_rider, "Hub"), (hub_id, hub_rider, "South")):
        available = request(f"/orders/rider/{rider_id}/available?destWarehouseName=Demo%20{destination}", token=token)
        assert any(item["id"] == order_id for item in available)
        trip = request(f"/orders/dispatch-batch?riderId={rider_id}", body=[order_id], token=token)
        request(f"/orders/dispatch/{trip['id']}/deliver", method="PUT", token=token, text_response=True)
    dropoff = request(f"/courier/{dropoff_id}/take-delivery/{order_id}",
                      method="POST", token=dropoff_courier)
    request(f"/courier/task/{dropoff['id']}/complete-delivery", method="PUT", token=dropoff_courier,
            text_response=True)
    assert request(f"/orders/{order_id}", token=customer)["order"]["status"] == "DELIVERED"
    assert any(item["id"] == order_id for item in request("/orders?pageSize=100", token=customer)["items"])

    errand = request("/orders/createOrder", body={**address, "businessType": "1", "errandType": "collect"},
                     token=customer)
    errand_id = errand["id"]
    assert errand["status"] == "ERRAND_PENDING" and "verifyCode" not in errand
    code = request(f"/orders/{errand_id}", token=customer)["verifyCode"]
    assert isinstance(code, str) and len(code) == 4
    request(f"/orders/errands/{errand_id}/claim", method="POST", token=north_rider)
    request(f"/orders/errands/{errand_id}/claim", 409, method="POST", token=hub_rider)
    request(f"/orders/errands/{errand_id}/pickup", method="PUT", token=north_rider)
    wrong_code = "0001" if code == "0000" else "0000"
    request(f"/orders/errands/{errand_id}/deliver", 400, body={"verifyCode": wrong_code},
            method="PUT", token=north_rider)
    delivered = request(f"/orders/errands/{errand_id}/deliver", body={"verifyCode": code},
                        method="PUT", token=north_rider)
    assert delivered["status"] == "DELIVERED" and "verifyCode" not in delivered
    print(f"Passed: three roles, access control, multi-stop logistics #{order_id}, errand #{errand_id}")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--base-url", default="http://127.0.0.1:8080")
    verify_workflows(parser.parse_args().base_url)
