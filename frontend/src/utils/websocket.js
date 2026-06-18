/**
 * WebSocket 传感器实时数据订阅。
 * 连接 /ws/sensor，按 greenhouseId 订阅，自动重连。
 */
export class SensorWS {
  constructor() {
    this.ws = null;
    this.listeners = [];
    this.greenhouseId = null;
    this.reconnectTimer = null;
    this.connected = false;
  }

  connect(greenhouseId) {
    if (this.greenhouseId === greenhouseId && this.connected) return;
    this.greenhouseId = greenhouseId;
    this._doConnect();
  }

  _doConnect() {
    if (this.ws) { try { this.ws.close(); } catch {} }
    const proto = location.protocol === 'https:' ? 'wss:' : 'ws:';
    const url = `${proto}//${location.host}/ws/sensor`;
    this.ws = new WebSocket(url);

    this.ws.onopen = () => {
      this.connected = true;
      this.ws.send(JSON.stringify({ type: 'subscribe', greenhouseId: this.greenhouseId }));
    };

    this.ws.onmessage = (e) => {
      try {
        const data = JSON.parse(e.data);
        if (data.type === 'pong') return;
        this.listeners.forEach(fn => fn(data));
      } catch {}
    };

    this.ws.onclose = () => {
      this.connected = false;
      if (this.reconnectTimer) clearTimeout(this.reconnectTimer);
      this.reconnectTimer = setTimeout(() => this._doConnect(), 3000);
    };

    this.ws.onerror = () => { this.ws?.close(); };
  }

  onData(fn) { this.listeners.push(fn); }

  disconnect() {
    if (this.reconnectTimer) clearTimeout(this.reconnectTimer);
    this.connected = false;
    this.greenhouseId = null;
    this.listeners = [];
    if (this.ws) { try { this.ws.close(); } catch {} }
    this.ws = null;
  }
}

/** 将 MQTT 格式转为前端统一格式 */
function normalizeData(raw) {
  try {
    const d = typeof raw === 'string' ? JSON.parse(raw) : raw;
    const s = d.sensors || {};
    const a = d.actuators || {};
    return {
      Temperature: s.temperature,
      Humidity: s.humidity,
      Luminance: s.light,
      SoilMoisture: s.soil_moisture,
      LightStatus: a.light ? 'ON' : 'OFF',
      MotorStatus: a.fan ? 'ON' : 'OFF',
      PumpStatus: a.pump ? 'ON' : 'OFF',
      CurtainStatus: a.curtain ? 'ON' : 'OFF',
      device_id: d.device_id,
      timestamp: d.timestamp,
    };
  } catch { return null; }
}

export const sensorWS = new SensorWS();
export { normalizeData };
