# test_connector.py
'''
import os
from app import connectors
# use same env values your orchestrator uses
gateway_ip = os.environ.get("GATEWAY_IP", "127.0.0.1")
gateway_user = os.environ.get("GATEWAY_USER", "kate")
gateway_pw  = os.environ.get("GATEWAY_PW", "")  # fallback if you have it, else blank
set_name = "blacklist"
test_ip = "198.51.100.5"

ok, msg = connectors.add_ip_to_nft_set(gateway_ip, gateway_user, gateway_pw, set_name, test_ip)
print("RESULT:", ok)
print("MESSAGE:", msg)
'''
# test_connector.py
import os
from app import connectors

GATEWAY_IP = os.environ.get("GATEWAY_IP", "127.0.0.1")
GATEWAY_USER = os.environ.get("GATEWAY_USER", "kate")
GATEWAY_PW = os.environ.get("GATEWAY_PW", "")
SET_NAME = os.environ.get("NFT_SET_NAME", "blacklist")
TEST_IP = "198.51.100.250"

def run():
    print("\n=== CONNECTOR TEST ===")
    print("Gateway:", GATEWAY_IP, "User:", GATEWAY_USER)
    print("Using key:", os.environ.get("GATEWAY_PKEY"))

    print("\nAdding test IP:", TEST_IP)
    ok, msg = connectors.add_ip_to_nft_set(GATEWAY_IP, GATEWAY_USER, GATEWAY_PW, SET_NAME, TEST_IP)
    print("ADD:", ok, msg)

    print("\nRemoving test IP:", TEST_IP)
    ok2, msg2 = connectors.remove_ip_from_nft_set(GATEWAY_IP, GATEWAY_USER, GATEWAY_PW, SET_NAME, TEST_IP)
    print("REMOVE:", ok2, msg2)

if __name__ == "__main__":
    run()
