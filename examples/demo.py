"""Create an isolated example and reconcile both January reports. Requires a running API and Python 3."""
import json
import os
import sys
import uuid
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen


BASE = os.environ.get("LEDGER_URL", "http://127.0.0.1:8080").rstrip("/") + "/api/v1"
KEY = os.environ.get("LEDGER_API_KEY", "demo-alpha")


def call(method, path, body=None):
    data = json.dumps(body).encode() if body is not None else None
    req = Request(BASE + path, data=data, method=method, headers={
        "X-API-Key": KEY, "Content-Type": "application/json",
    })
    with urlopen(req, timeout=10) as response:
        return response.status, json.load(response)


def main():
    run = uuid.uuid4().hex[:12]

    def create(collection, name):
        _, obj = call("POST", "/" + collection, {"name": name + " " + run})
        return obj["id"]

    cedar = create("funds", "Cedar Fund")
    lake = create("funds", "Lake Fund")
    alex = create("investors", "Alex Trust")
    jo = create("investors", "Jo Partners")
    postings = [
        (cedar, alex, "CONTRIBUTION", "1000.10", "2026-01-01"),
        (cedar, jo, "INTEREST_INCOME", "0.20", "2026-01-31"),
        (cedar, alex, "DISTRIBUTION", "100.00", "2026-01-31"),
        (cedar, jo, "GENERAL_EXPENSE", "5.05", "2026-01-15"),
        (cedar, alex, "MANAGEMENT_FEE", "10.00", "2026-01-15"),
        (cedar, alex, "CONTRIBUTION", "500.00", "2026-02-01"),
        (lake, alex, "CONTRIBUTION", "20.00", "2026-01-05"),
    ]
    for i, (fund, investor, kind, amount, date) in enumerate(postings, start=1):
        body = {"externalReference": f"{run}-{i}", "fundId": fund, "investorId": investor,
                "type": kind, "amount": amount, "transactionDate": date}
        status, receipt = call("POST", "/transactions", body)
        if status != 201:
            raise ValueError(f"Expected a new posting, received {status}")
        if i == 1:
            status, replay = call("POST", "/transactions", body)
            if status != 200 or receipt != replay:
                raise ValueError("The retried posting did not return the original receipt")
            print("Retried contribution returned the original receipt:", receipt["id"])

    period = "?from=2026-01-01&to=2026-01-31"
    checks = [
        ("Cedar Fund", f"/funds/{cedar}/report", (5, "1000.30", "115.05", "885.25")),
        ("Alex Trust", f"/investors/{alex}/report", (4, "1020.10", "110.00", "910.10")),
    ]
    for name, route, expected in checks:
        _, report = call("GET", route + period)
        actual = tuple(report[k] for k in ("transactionCount", "credits", "debits", "netCashFlow"))
        if actual != expected:
            raise ValueError(f"{name} expected {expected}, received {actual}")
        print(f"{name:12}  {actual[0]} transactions   credits {actual[1]}   debits {actual[2]}   net {actual[3]} USD")
        print(" " * 14 + BASE + route + period)


if __name__ == "__main__":
    try:
        main()
    except HTTPError as error:
        sys.exit(f"HTTP {error.code}: {error.read().decode()}")
    except (URLError, ValueError) as error:
        sys.exit(str(error))
