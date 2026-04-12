# zeek_runner.py
import subprocess, shlex
from pathlib import Path

def _win_to_wsl_path(win_path: str) -> str:
    proc = subprocess.run(["wsl", "wslpath", "-a", "-u", win_path],
                          capture_output=True, text=True)
    out = proc.stdout.strip()
    if out:
        return out
    # fallback
    p = Path(win_path)
    drive = p.drive.rstrip(":").lower()
    tail = p.as_posix().lstrip("/").split(":", 1)[-1]
    return f"/mnt/{drive}{tail}"

def _run_wsl_cmd(cmd: str):
    return subprocess.run(["wsl", "bash", "-lc", cmd],
                          capture_output=True, text=True)

def run_zeek(win_pcap_path: str, zeek_bin_in_wsl: str = "/usr/local/zeek/bin/zeek") -> str:
    win_pcap = Path(win_pcap_path).resolve()
    if not win_pcap.exists():
        raise FileNotFoundError(f"PCAP not found on Windows filesystem: {win_pcap}")

    win_dir = win_pcap.parent
    pcap_name = win_pcap.name

    # WSL dir (e.g., /mnt/d/...)
    wsl_dir = _win_to_wsl_path(str(win_dir))
    wsl_dir_q = shlex.quote(wsl_dir)
    zeek_q = shlex.quote(zeek_bin_in_wsl)
    pcap_q = shlex.quote(pcap_name)

    # exactly the command you tested manually
    bash_cmd = f"cd {wsl_dir_q} && {zeek_q} -r {pcap_q}"

    proc = _run_wsl_cmd(bash_cmd)

    if proc.returncode != 0:
        raise RuntimeError(
            f"Zeek failed (exit {proc.returncode}).\nWSL cmd: {bash_cmd}\n\nSTDOUT:\n{proc.stdout}\n\nSTDERR:\n{proc.stderr}"
        )

    # expected conn.log next to pcap on Windows side
    win_conn = win_dir / "conn.log"
    if not win_conn.exists():
        # search common WSL places and move conn.log into win_dir if found
        find_cmd = r"find ~ /tmp /var/tmp -maxdepth 3 -type f -name conn.log -print -quit || true"
        find_proc = _run_wsl_cmd(find_cmd)
        found = find_proc.stdout.strip().splitlines()
        if found:
            candidate = found[0].strip()
            move_cmd = f"mv {shlex.quote(candidate)} {wsl_dir_q}/conn.log && echo moved || true"
            mv_proc = _run_wsl_cmd(move_cmd)
            if mv_proc.returncode != 0 and "moved" not in (mv_proc.stdout + mv_proc.stderr):
                raise RuntimeError(f"Failed to move conn.log from {candidate} to {wsl_dir}. mv stdout/stderr:\n{mv_proc.stdout}\n{mv_proc.stderr}")
        else:
            files = [p.name for p in win_dir.iterdir()]
            raise FileNotFoundError(f"Zeek did not create conn.log in {win_dir}, and none found in common WSL locations. Files present: {files}")

    # Cleanup: delete everything except conn.log
    for p in win_dir.iterdir():
        if p.suffix == ".log" and p.name != "conn.log":
            try:
                p.unlink()
            except Exception as e:
                print(f"Warning: could not delete {p}: {e}")

    return str(win_conn)
