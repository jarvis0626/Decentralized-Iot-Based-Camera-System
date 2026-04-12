# app/connectors.py
import os
import logging
import paramiko
import io
from typing import Tuple, Optional

logger = logging.getLogger("connectors")


def _load_pkey_from_path(path: str, password: Optional[str] = None):
    """
    Try to load a Paramiko PKey from a filesystem path.
    Supports RSA and Ed25519 keys.
    Returns a PKey or raises.
    """
    expanded = os.path.expanduser(path)
    try:
        return paramiko.Ed25519Key.from_private_key_file(expanded, password=password)
    except Exception:
        pass
    try:
        return paramiko.RSAKey.from_private_key_file(expanded, password=password)
    except Exception:
        pass
    # Try ECDSA as a last resort
    try:
        return paramiko.ECDSAKey.from_private_key_file(expanded, password=password)
    except Exception:
        pass
    raise ValueError("Unsupported or invalid private key file")


def _load_pkey_from_string(key_str: str, password: Optional[str] = None):
    """
    Try to load a Paramiko PKey from a string (in-memory private key).
    Supports ed25519, RSA, ECDSA.
    """
    fh = io.StringIO(key_str)
    try:
        fh.seek(0)
        return paramiko.Ed25519Key.from_private_key(fh, password=password)
    except Exception:
        pass
    fh.seek(0)
    try:
        return paramiko.RSAKey.from_private_key(fh, password=password)
    except Exception:
        pass
    fh.seek(0)
    try:
        return paramiko.ECDSAKey.from_private_key(fh, password=password)
    except Exception:
        pass
    raise ValueError("Unsupported or invalid private key data")


def _try_connect_with_key(client: paramiko.SSHClient, host: str, port: int, user: str,
                          key_path: Optional[str], key_data: Optional[str], password: Optional[str],
                          timeout: int) -> None:
    """
    Attempts to connect the given client with the available key options.
    Raises the last raised exception if all methods fail.
    """
    last_exc = None
    # try key file path first, if provided
    if key_path:
        try:
            logger.debug("Attempting key auth using key file %s", key_path)
            # prefer key_filename when using a file path (Paramiko will handle file permissions)
            client.connect(hostname=host, port=port, username=user, key_filename=key_path, timeout=timeout)
            return
        except Exception as e:
            logger.debug("Key file auth failed: %s", e)
            last_exc = e

    # try key data (in-memory)
    if key_data:
        try:
            logger.debug("Attempting key auth using key data from environment")
            pkey = _load_pkey_from_string(key_data)
            client.connect(hostname=host, port=port, username=user, pkey=pkey, timeout=timeout)
            return
        except Exception as e:
            logger.debug("In-memory key auth failed: %s", e)
            last_exc = e

    # if no key worked, raise the last exception so caller can decide to fallback to password
    if last_exc:
        raise last_exc

    # if no key attempt was made, just raise to indicate no key auth attempted
    raise RuntimeError("No key authentication attempted")


def _ssh_run_cmd(host: str, user: str, password: str, cmd: str, timeout: int = 10, port: int = 22) -> Tuple[int, str, str]:
    """
    Run a remote command via SSH and return (exit_status, stdout, stderr).
    Will attempt key-based authentication (env vars) and fall back to password auth.
    Environment variables:
      - GATEWAY_KEY_PATH -> path to private key file
      - GATEWAY_KEY_DATA -> private key contents (string)
      - GATEWAY_KEY_PASSPHRASE -> optional passphrase for the private key
      - GATEWAY_PORT -> port (overridden by port arg)
    """
    client = paramiko.SSHClient()
    client.set_missing_host_key_policy(paramiko.AutoAddPolicy())

    # read env
    key_path = os.environ.get("GATEWAY_KEY_PATH")
    key_data = os.environ.get("GATEWAY_KEY_DATA")
    key_pass = os.environ.get("GATEWAY_KEY_PASSPHRASE")
    env_port = os.environ.get("GATEWAY_PORT")
    if env_port:
        try:
            port = int(env_port)
        except Exception:
            logger.debug("Invalid GATEWAY_PORT ignored: %s", env_port)

    try:
        # Try key-based auth first if any key info available
        if key_path or key_data:
            try:
                _try_connect_with_key(client, host, port, user, key_path, key_data, key_pass, timeout)
            except Exception as key_exc:
                # if key auth fails, try password if provided
                logger.info("Key auth failed, will fallback to password if available: %s", key_exc)
                if password:
                    client.connect(hostname=host, port=port, username=user, password=password, timeout=timeout)
                else:
                    # return a consistent error tuple
                    logger.exception("Key auth failed and no password provided")
                    return 255, "", str(key_exc)
        else:
            # No key configured; try password auth
            if password:
                client.connect(hostname=host, port=port, username=user, password=password, timeout=timeout)
            else:
                msg = "No authentication credentials available (no key and no password)"
                logger.error(msg)
                return 255, "", msg

        # Execute command
        stdin, stdout, stderr = client.exec_command(cmd, timeout=timeout)
        out = stdout.read().decode("utf-8", errors="ignore")
        err = stderr.read().decode("utf-8", errors="ignore")
        # get exit status
        exit_status = stdout.channel.recv_exit_status()

        # log a bit for debugging
        if out:
            logger.info("SSH OUT: %s", out.strip())
        if err:
            logger.info("SSH ERR: %s", err.strip())

        return exit_status, out, err

    except Exception as e:
        logger.exception("SSH command failed: %s", e)
        # consistent return format expected by the rest of the app
        return 255, "", str(e)
    finally:
        try:
            client.close()
        except Exception:
            pass


def add_ip_to_nft_set(gateway_ip: str, user: str, password: str, set_name: str, ip: str, timeout: int = 10) -> Tuple[bool, str]:
    """
    Add an IP to the nftables set on the gateway.

    Returns (ok: bool, message: str)
    """
    port = int(os.environ.get("GATEWAY_PORT", "22"))
    # run nft via sudo (use absolute path to be explicit)
    nft = "/usr/sbin/nft"

    # Ensure table, set, and chain exist (idempotent)
    # Use quoted braces carefully - we run the whole command string remotely, so keep it simple.
    setup_cmds = [
        f"sudo {nft} add table inet filter || true",
        # try to add set if missing - using single-line add set (param expansion avoided)
        f"sudo {nft} add set inet filter {set_name} {{ type ipv4_addr; flags timeout; }} || true",
        f"sudo {nft} add chain inet filter input {{ type filter hook input priority 0; policy accept; }} || true",
        # add rule that drops packets from set (idempotent)
        f"sudo {nft} add rule inet filter input ip saddr @{set_name} drop || true"
    ]

    for cmd in setup_cmds:
        rc, out, err = _ssh_run_cmd(gateway_ip, user, password, cmd, timeout=timeout, port=port)
        # continue even if some setup commands return non-zero; they might already exist

    # Now add the element
    add_cmd = f"sudo {nft} add element inet filter {set_name} {{ {ip} }}"
    rc, out, err = _ssh_run_cmd(gateway_ip, user, password, add_cmd, timeout=timeout, port=port)

    if rc == 0:
        return True, "ok"

    # Some nft implementations return useful stderr messages — detect common successes
    lowered = (err or out or "").lower()
    if "exists" in lowered or "already" in lowered:
        return True, "already_present"

    # permission errors
    if "permission" in lowered or "operation not permitted" in lowered:
        return False, err or out or "operation not permitted"

    # other errors: return False with error text
    return False, err or out or "unknown error"


def remove_ip_from_nft_set(gateway_ip: str, user: str, password: str, set_name: str, ip: str, timeout: int = 10) -> Tuple[bool, str]:
    """
    Remove an IP from the nftables set on the gateway.

    Returns (ok: bool, message: str)
    """
    port = int(os.environ.get("GATEWAY_PORT", "22"))
    nft = "/usr/sbin/nft"

    cmd = f"sudo {nft} delete element inet filter {set_name} {{ {ip} }}"
    rc, out, err = _ssh_run_cmd(gateway_ip, user, password, cmd, timeout=timeout, port=port)

    if rc == 0:
        return True, "removed"

    lowered = (err or out or "").lower()
    if "not found" in lowered or "no such" in lowered or "doesn't exist" in lowered:
        return True, "already_removed"

    return False, err or out or "unknown error"
