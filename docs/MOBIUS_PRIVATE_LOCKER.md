# Mobius Private Locker

Mobius Locker is an optional Docker-backed execution boundary for project tasks. It is independent of NVIDIA Nova and NVIDIA NOCA.

## Security model

- The container runs without network access (`--network=none`), Linux capabilities (`--cap-drop=ALL`), or privilege escalation (`no-new-privileges`).
- Its root filesystem is read-only; `/tmp` is a bounded tmpfs; process count, memory, CPU and execution time are capped.
- Only the user-selected project workspace is mounted. It is read-only by default; write access is a separate, explicitly approved task permission.
- No home directory, browser profile, SSH directory, cloud credentials or provider keys are mounted or passed through.
- The desktop main process shows a native approval dialog before every task. The renderer cannot execute Docker directly.
- The task command is selected from a fixed allowlist and arguments are passed without a shell.

## Important boundary

The Locker is an additional execution isolation layer, not a claim of perfect containment. Docker daemon access is powerful, and container vulnerabilities or unsafe host configuration can weaken isolation. Keep Docker patched, do not mount the Docker socket into the container, and do not add privileged mode, host networking, host PID namespaces or arbitrary host mounts. Sensitive data deliberately present in the selected workspace can still be read by the task.

## Build the local image

From the repository root:

```bash
docker build --pull -t helix-mobius-sandbox:latest -f desktop/sandbox/Dockerfile .
```

The runtime uses `--pull=never`; it will not fetch images automatically during a task. Start Docker Desktop / Docker Engine before using the Locker.

## Supported commands

`node`, `npm`, `npx`, `git`, `python3`, and `pip3` are allowed inside the container. Extend this list only after reviewing the container image and security implications.

The Locker is currently available only in the HELIX Electron desktop app. Browser-only and Android clients do not receive host command access. Android remote execution requires a separate authenticated relay and per-device authorization, which is not part of this implementation.

## Validation

`npm test` includes mocked Docker invocation tests. Real validation requires Docker installed and a disposable test workspace. Do not run untrusted tasks against a personal workspace.
