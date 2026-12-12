# 璀璨宝熊 Python 服务端 (`server-py`)

与 Android APK、Web 网页端 100% 协议兼容（Protocol v1）。

## Ubuntu 部署

```bash
sudo apt update && sudo apt install -y python3 python3-venv python3-pip
cd server-py
python3 -m venv .venv
source .venv/bin/activate
pip install -r requirements.txt
python3 -m gemguild_server --host 0.0.0.0 --port 8080
```
