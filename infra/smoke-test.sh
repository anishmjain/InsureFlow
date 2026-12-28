#!/usr/bin/env bash
# Checks a running system from outside: create a quote, issue it, then wait for
# billing to raise the invoice. Adds one real policy to whatever it runs against.
#
#   docker compose --profile apps up --build -d
#   bash infra/smoke-test.sh

set -euo pipefail

POLICY_URL="${POLICY_URL:-http://localhost:8081}"
BILLING_URL="${BILLING_URL:-http://localhost:8082}"
BILLING_DB="${BILLING_DB:-billing_db}"

wait_until_up() {
    for _ in $(seq 60); do
        if curl -fs "$1/actuator/health" > /dev/null; then
            echo "up: $1"
            return
        fi
        sleep 2
    done
    echo "FAILED: $1 did not start" >&2
    exit 1
}

# Reads one text field from a flat JSON response.
field() {
    sed -n "s/.*\"$1\":\"\([^\"]*\)\".*/\1/p"
}

wait_until_up "$POLICY_URL"
wait_until_up "$BILLING_URL"

policy_id=$(curl -fsS -X POST "$POLICY_URL/api/policies" -H 'Content-Type: application/json' -d '{
    "customerId": "CUS-SMOKE", "productCode": "MOTOR_COMP",
    "premiumAmount": 10000.00, "premiumCurrency": "INR", "paymentFrequency": "MONTHLY",
    "inceptionDate": "2027-01-01", "expiryDate": "2028-01-01"}' | field policyId)
policy_number=$(curl -fsS -X POST "$POLICY_URL/api/policies/$policy_id/issue" | field policyNumber)
echo "issued: $policy_number"

# The invoice arrives through Kafka a little later, so keep looking for a while.
expected="1 invoice, 12 instalments, 10000.00"
for _ in $(seq 30); do
    found=$(docker compose exec -T postgres psql -U "${POSTGRES_USER:-insureflow}" -d "$BILLING_DB" -Atc "
        SELECT count(DISTINCT invoice_id) || ' invoice, ' || count(*) || ' instalments, ' || coalesce(sum(amount), 0)
        FROM invoice JOIN instalment USING (invoice_id) WHERE policy_number = '$policy_number'")
    if [ "$found" = "$expected" ]; then
        echo "billed: $found"
        exit 0
    fi
    sleep 2
done
echo "FAILED: expected $expected, found $found" >&2
exit 1
