"""
查询传感器数据工具
MaxKB 工具配置用 Python 脚本
调用 greenhouse-app 内部 API 获取指定大棚的最新传感器数据
"""

import os
import requests
import json
import socket

# 自动检测：Docker 内用 nginx，宿主机用 localhost
def get_api_base():
    try:
        socket.gethostbyname("nginx")
        return "http://nginx:8081"
    except:
        return "http://localhost:8081"

API_BASE = get_api_base()
LOGIN_URL = f"{API_BASE}/api/auth/login"
SENSOR_URL = f"{API_BASE}/api/sensor/request"

# 默认登录凭据
DEFAULT_USERNAME = os.environ.get("GREENHOUSE_API_USERNAME", "")
DEFAULT_PASSWORD = os.environ.get("GREENHOUSE_API_PASSWORD", "")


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


def query_sensor_data(greenhouse_id="gh_01", username=None, password=None):
    """
    查询指定大棚的最新传感器数据

    Args:
        greenhouse_id: 大棚ID，默认 "gh_01"
        username: 登录用户名（可选）
        password: 登录密码（可选）

    Returns:
        dict: 传感器数据，包含 Temperature, Humidity, Luminance, SoilMoisture, LightStatus, MotorStatus 等
    """
    token = get_token(username, password)
    headers = {"Authorization": f"Bearer {token}"}
    resp = requests.post(
        SENSOR_URL,
        json={"greenhouseId": greenhouse_id, "action": "request_data"},
        headers=headers,
        timeout=10
    )
    resp.raise_for_status()
    result = resp.json()
    if result.get("code") == 200:
        return result["data"]
    raise Exception(f"查询失败: {result.get('message', '未知错误')}")


def main():
    """MaxKB 工具入口函数。支持命令行参数：python query_sensor.py <greenhouse_id>"""
    import sys
    args = sys.argv[1:] if len(sys.argv) > 1 else []
    greenhouse_id = args[0] if len(args) > 0 else os.environ.get("GREENHOUSE_ID", "gh_01")

    try:
        data = query_sensor_data(greenhouse_id)
        output = {
            "temperature": data.get("Temperature"),
            "humidity": data.get("Humidity"),
            "luminance": data.get("Luminance"),
            "soil_moisture": data.get("SoilMoisture"),
            "light_status": data.get("LightStatus"),
            "motor_status": data.get("MotorStatus"),
            "device_id": data.get("device_id"),
            "timestamp": data.get("timestamp")
        }
        return json.dumps(output, ensure_ascii=False, indent=2)
    except Exception as e:
        return json.dumps({"error": str(e)}, ensure_ascii=False)


if __name__ == "__main__":
    print(main())
