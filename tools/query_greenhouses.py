"""
查询大棚列表工具
MaxKB 工具配置用 Python 脚本
调用 greenhouse-app 内部 API 获取所有大棚的列表和基本信息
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
OVERVIEW_URL = f"{API_BASE}/api/overview"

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


def query_greenhouse_list(username=None, password=None):
    """
    查询所有大棚列表

    Returns:
        list: 大棚列表，每项包含 greenhouseId, name, latestData, deviceStatus
    """
    token = get_token(username, password)
    headers = {"Authorization": f"Bearer {token}"}
    resp = requests.get(OVERVIEW_URL, headers=headers, timeout=10)
    resp.raise_for_status()
    result = resp.json()
    if result.get("code") == 200:
        return result["data"]
    raise Exception(f"查询失败: {result.get('message', '未知错误')}")


def main():
    """MaxKB 工具入口函数"""
    try:
        greenhouses = query_greenhouse_list()
        # 格式化输出
        output = []
        for gh in greenhouses:
            latest = gh.get("latestData", {})
            output.append({
                "greenhouse_id": gh.get("greenhouseId"),
                "name": gh.get("name"),
                "temperature": latest.get("temperature"),
                "humidity": latest.get("humidity"),
                "luminance": latest.get("luminance"),
                "device_status": gh.get("deviceStatus"),
                "has_warning": gh.get("hasWarning")
            })
        return json.dumps(output, ensure_ascii=False, indent=2)
    except Exception as e:
        return json.dumps({"error": str(e)}, ensure_ascii=False)


if __name__ == "__main__":
    print(main())
