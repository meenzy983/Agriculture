#!/usr/bin/env python3
"""
智慧大棚 IoT 硬件模拟器
模拟传感器设备上报数据 + 接收控制指令

使用方法: python3 simulator.py
"""

import os
import json
import time
import random
import threading
import sys

try:
    import paho.mqtt.client as mqtt
except ImportError:
    print("请先安装: pip3 install paho-mqtt")
    sys.exit(1)

# ============ 配置 ============
BROKER = os.environ.get("MQTT_BROKER", "mqtt")
PORT = int(os.environ.get("MQTT_PORT", "1883"))
DEVICE_ID = os.environ.get("DEVICE_ID", "device")
MQTT_USERNAME = os.environ.get("MQTT_USERNAME", "")
MQTT_PASSWORD = os.environ.get("MQTT_PASSWORD", "")

# 模拟传感器初始值
sensor_data = {
    "temperature": 25.0,
    "humidity": 60.0,
    "light": 500.0,
    "soil_moisture": 45.0,
}

# 设备状态
device_state = {
    "light": False,
    "fan": False,
    "pump": False,
    "curtain": False,
}

# MQTT 主题
TOPIC_DATA = f"greenhouse/{DEVICE_ID}/data"
TOPIC_CONTROL = "greenhouse/+/command"


class GreenhouseSimulator:
    def __init__(self):
        self.client = mqtt.Client(mqtt.CallbackAPIVersion.VERSION2, client_id=DEVICE_ID)
        if MQTT_USERNAME:
            self.client.username_pw_set(MQTT_USERNAME, MQTT_PASSWORD)
        self.client.on_connect = self.on_connect
        self.client.on_message = self.on_message
        self.running = True
        self.publish_interval = 2  # 每2秒上报一次

    def on_connect(self, client, userdata, flags, rc, properties=None):
        print(f"[MQTT] 已连接到 {BROKER}:{PORT}")
        client.subscribe(TOPIC_CONTROL)
        print(f"[MQTT] 已订阅控制主题: {TOPIC_CONTROL}")

    def on_message(self, client, userdata, msg):
        try:
            payload = json.loads(msg.payload.decode())
            print(f"\n[收到指令] {json.dumps(payload, ensure_ascii=False)}")
            self.handle_command(payload)
        except Exception as e:
            print(f"[错误] 解析指令失败: {e}")

    def handle_command(self, cmd):
        # 支持两种格式
        # 格式1: 后端格式 {"command_name": "...", "paras": {"Light": "ON", "Motor": "OFF"}}
        # 格式2: 模拟器格式 {"device": "light", "action": true}
        device = cmd.get("device", "")
        action = cmd.get("action", True)

        paras = cmd.get("paras", {})
        if paras:
            # 后端格式: 同时设置多个设备状态
            device_map = {"Light": "light", "Motor": "fan", "Pump": "pump", "Curtain": "curtain"}
            action_map = {"ON": True, "OFF": False}
            for key, value in paras.items():
                if key in device_map:
                    dev = device_map[key]
                    act = action_map.get(value, False)
                    device_state[dev] = act
                    device_names = {"light": "补光灯", "fan": "通风风扇", "pump": "灌溉水泵", "curtain": "遮阳帘"}
                    print(f"[设备响应] {device_names.get(dev, dev)} 已{'开启' if act else '关闭'}")
            # 处理传感器变化
            if device_state.get("fan"):
                sensor_data["temperature"] -= 2.0
                sensor_data["humidity"] += 3.0
            if device_state.get("pump"):
                sensor_data["soil_moisture"] += 15.0
                sensor_data["humidity"] += 5.0
            if device_state.get("light"):
                sensor_data["light"] = min(1500, sensor_data["light"] + 200.0)
            return

        if device in device_state:
            device_state[device] = action
            status = "开启" if action else "关闭"
            device_names = {
                "light": "补光灯",
                "fan": "通风风扇",
                "pump": "灌溉水泵",
                "curtain": "遮阳帘",
            }
            name = device_names.get(device, device)
            print(f"[设备响应] {name} 已{status}")

            # 模拟设备状态变化对传感器的影响
            if device == "fan" and action:
                sensor_data["temperature"] -= 2.0
                sensor_data["humidity"] += 3.0
                print("[传感器变化] 温度↓ 湿度↑ (风扇降温效果)")
            elif device == "pump" and action:
                sensor_data["soil_moisture"] += 15.0
                sensor_data["humidity"] += 5.0
                print("[传感器变化] 土壤湿度↑ 湿度↑ (灌溉效果)")
            elif device == "light" and action:
                sensor_data["light"] = min(1500, sensor_data["light"] + 200.0)
                print("[传感器变化] 光照↑ (补光灯效果)")
            elif device == "curtain" and action:
                sensor_data["light"] -= 300.0
                print("[传感器变化] 光照↓ (遮阳帘效果)")
        else:
            print(f"[未知设备] {device}")

    def simulate_sensors(self):
        """模拟传感器自然变化"""
        sensor_data["temperature"] += random.uniform(-0.5, 0.5)
        sensor_data["temperature"] = max(15, min(40, sensor_data["temperature"]))

        sensor_data["humidity"] += random.uniform(-1, 1)
        sensor_data["humidity"] = max(20, min(95, sensor_data["humidity"]))

        hour = time.localtime().tm_hour
        if 6 <= hour <= 18:
            target_light = 800 + 400 * (1 - abs(hour - 12) / 6)
        else:
            target_light = 50
        sensor_data["light"] += (target_light - sensor_data["light"]) * 0.1
        sensor_data["light"] = max(0, min(1500, sensor_data["light"]))

        sensor_data["soil_moisture"] -= 0.3
        sensor_data["soil_moisture"] = max(10, min(80, sensor_data["soil_moisture"]))

    def publish_data(self):
        """上报传感器数据"""
        payload = {
            "device_id": DEVICE_ID,
            "timestamp": int(time.time() * 1000),
            "sensors": {
                "temperature": round(sensor_data["temperature"], 1),
                "humidity": round(sensor_data["humidity"], 1),
                "light": round(sensor_data["light"], 0),
                "soil_moisture": round(sensor_data["soil_moisture"], 1),
            },
            "actuators": dict(device_state),
        }
        self.client.publish(TOPIC_DATA, json.dumps(payload, ensure_ascii=False))

    def publish_loop(self):
        """定时上报数据"""
        while self.running:
            self.simulate_sensors()
            self.publish_data()
            time.sleep(self.publish_interval)

    def run(self):
        print("=" * 60)
        print("  🌱 智慧大棚 IoT 硬件模拟器")
        print("=" * 60)
        print(f"  Broker: {BROKER}:{PORT}")
        print(f"  设备ID: {DEVICE_ID}")
        print(f"  上报主题: {TOPIC_DATA}")
        print(f"  控制主题: {TOPIC_CONTROL}")
        print("=" * 60)

        try:
            self.client.connect(BROKER, PORT, 60)
        except Exception as e:
            print(f"[错误] 无法连接 MQTT Broker: {e}")
            return

        pub_thread = threading.Thread(target=self.publish_loop, daemon=True)
        pub_thread.start()
        self.client.loop_forever()


if __name__ == "__main__":
    sim = GreenhouseSimulator()
    sim.run()
