/**
 * WebSocket 传感器实时数据订阅。
 * 连接 /ws/sensor，按 greenhouseId 订阅，无限重连（适配 ngrok 等冷启动场景）。
 */
export class SensorWS {
  constructor() {
    this.ws = null;
    this.listeners = [];
    this.greenhouseId = null;
    this.reconnectTimer = null;
    this.connected = false;
    this.reconnectAttempts = 0;
    this.reconnectDelay = 1000;
    this.maxReconnectDelay = 15000;
  }

  connect(greenhouseId) {
    if (this.greenhouseId === greenhouseId && this.connected) return;
    this.greenhouseId = greenhouseId;
    this.reconnectAttempts = 0;
    this._doConnect();
  }

  _doConnect() {
    if (this.ws) {
      try { this.ws.close(); } catch {}
    }

    const proto = location.protocol === 'https:' ? 'wss:' : 'ws:';
    const url = `${proto}//${location.host}/ws/sensor`;
    console.log('[WS] connecting to', url);
    this.ws = new WebSocket(url);

    this.ws.onopen = () => {
      console.log('[WS] connected, subscribing to', this.greenhouseId);
      this.connected = true;
      this.reconnectAttempts = 0;
      this.reconnectDelay = 1000;
      if (this.greenhouseId) {
        this.ws.send(JSON.stringify({ type: 'subscribe', greenhouseId: this.greenhouseId }));
      }
    };

    this.ws.onmessage = (e) => {
      try {
        const data = JSON.parse(e.data);
        if (data.type === 'pong') return;
        this.listeners.forEach(fn => fn(data));
      } catch (err) {
        console.error('[WS] parse error:', err);
      }
    };

    this.ws.onclose = () => {
      this.connected = false;
      console.log('[WS] closed, reconnecting...');
      this._scheduleReconnect();
    };

    this.ws.onerror = (err) => {
      console.error('[WS] error, will retry');
      if (this.ws) { this.ws.close(); }
    };
  }

  _scheduleReconnect() {
    if (this.reconnectTimer) clearTimeout(this.reconnectTimer);

    const delay = Math.min(
      this.reconnectDelay * Math.pow(1.5, this.reconnectAttempts),
      this.maxReconnectDelay
    );
    this.reconnectAttempts++;

    console.log(`[WS] retry ${this.reconnectAttempts} in ${Math.round(delay)}ms`);
    this.reconnectTimer = setTimeout(() => this._doConnect(), delay);
  }

  onData(fn) {
    if (!fn) {
      this.listeners = [];
      return;
    }
    this.listeners.push(fn);
  }

  disconnect() {
    if (this.reconnectTimer) clearTimeout(this.reconnectTimer);
    this.connected = false;
    this.greenhouseId = null;
    this.reconnectAttempts = 0;
    this.listeners = [];
    if (this.ws) {
      try { this.ws.close(); } catch {}
      this.ws = null;
    }
  }

  isConnected() {
    return this.connected && this.ws && this.ws.readyState === WebSocket.OPEN;
  }

  reconnect() {
    this.reconnectAttempts = 0;
    this.reconnectDelay = 1000;
    if (this.greenhouseId) this._doConnect();
  }
}

/** 将 MQTT 格式或后端 WebSocket 推送格式转为前端统一格式 */
function normalizeData(raw) {
  try {
    const d = typeof raw === 'string' ? JSON.parse(raw) : raw;
    if (d.Temperature !== undefined || d.LightStatus !== undefined) {
      return d;
    }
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
  } catch (err) {
    console.error('normalizeData error:', err);
    return null;
  }
}

export const sensorWS = new SensorWS();
export { normalizeData };
