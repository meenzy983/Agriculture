"""
控制设备工具
MaxKB 工具配置用 Python 脚本
调用 greenhouse-app 内部 API 远程控制大棚设备
"""

import os
import requests
import json
import socket

def get_api_base():
    try:
        socket.gethostbyname("nginx")
        return "http://nginx:8081"
    except:
        return "http://localhost:8081"

API_BASE = get_api_base()
LOGIN_URL = f"{API_BASE}/api/auth/login"
COMMAND_URL = f"{API_BASE}/api/device/command"

DEFAULT_USERNAME = os.environ.get("GREENHOUSE_API_USERNAME", "")
DEFAULT_PASSWORD = os.environ.get("GREENHOUSE_API_PASSWORD", "")

# 设备名称映射
DEVICE_MAP = {
    "补光灯": "Light",
    "灯光": "Light",
    "light": "Light",
    "通风风扇": "Motor",
    "风扇": "Motor",
    "motor": "Motor",
    "灌溉水泵": "Pump",
    "水泵": "Pump",
    "pump": "Pump",
    "遮阳帘": "Curtain",
    "帘子": "Curtain",
    "curtain": "Curtain"
}


def get_token(username=None, password=None):
    """获取 JWT Token"""
    username = username or DEFAULT_USERNAME
    password = password or DEFAULT_PASSWORD
    resp = requests.post(
        LOGIN_URL,
        json={"username": username, "password": password},
        timeout=10
    )
    resp.raise_for_status()
    data = resp.json()
    if data.get("success"):
        return data["token"]
    raise Exception(f"登录失败: {data.get('message', '未知错误')}")


def normalize_device(device_name):
    """将中文设备名转换为英文"""
    return DEVICE_MAP.get(device_name, device_name)


def control_device(greenhouse_id, device, turn_on, username=None, password=None):
    """
    控制指定大棚的设备

    Args:
        greenhouse_id: 大棚ID，如 "gh_01"
        device: 设备名称，支持中英文（补光灯/Light, 风扇/Motor, 水泵/Pump, 遮阳帘/Curtain）
        turn_on: 是否开启，True=开启，False=关闭
        username: 登录用户名（可选）
        password: 登录密码（可选）

    Returns:
        dict: 控制结果
    """
    token = get_token(username, password)
    headers = {"Authorization": f"Bearer {token}"}
    device_en = normalize_device(device)
    resp = requests.post(
        COMMAND_URL,
        params={
            "greenhouseId": greenhouse_id,
            "device": device_en,
            "turnOn": str(turn_on).lower()
        },
        headers=headers,
        timeout=10
    )
    resp.raise_for_status()
    result = resp.json()
    if result.get("code") == 200:
        return result["data"]
    raise Exception(f"控制失败: {result.get('message', '未知错误')}")


def main():
    """MaxKB 工具入口函数。支持从命令行参数或环境变量获取动态参数。"""
    import sys
    args = sys.argv[1:] if len(sys.argv) > 1 else []

    # 从命令行参数解析：python control_device.py <greenhouse_id> <device> <turn_on>
    greenhouse_id = args[0] if len(args) > 0 else os.environ.get("GREENHOUSE_ID", "gh_01")
    device = args[1] if len(args) > 1 else os.environ.get("DEVICE", "Light")
    turn_on_str = args[2] if len(args) > 2 else os.environ.get("TURN_ON", "true")
    turn_on = turn_on_str.lower() in ("true", "1", "on", "yes")

    try:
        data = control_device(greenhouse_id, device, turn_on)
        output = {
            "greenhouse_id": data.get("greenhouseId"),
            "device": data.get("device"),
            "turn_on": data.get("turnOn"),
            "status": data.get("status"),
            "mqtt_response": data.get("mqtt_response")
        }
        return json.dumps(output, ensure_ascii=False, indent=2)
    except Exception as e:
        return json.dumps({"error": str(e)}, ensure_ascii=False)


if __name__ == "__main__":
    print(main())
