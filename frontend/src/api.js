// src/api.js
import http from './utils/http';

/** 获取算术验证码 */
export async function getCaptcha() {
  return http.get('/captcha');
}

/** 校验算术验证码 */
export async function verifyCaptcha(captchaId, answer) {
  return http.post('/captcha/verify', { captchaId, answer });
}

// ==================== 通用接口 ====================

/**
 * 获取大棚列表（从 /api/overview 接口提取）
 * @returns {Promise<Array<{greenhouseId: string, name: string}>>}
 */
export async function fetchGreenhouses() {
  const res = await http.get('/overview');
  // 返回格式: { code: 200, data: [...] }
  return res.data.map(item => ({
    greenhouseId: item.greenhouseId,
    name: item.name
  }));
}

/**
 * 获取最新传感器数据（温度、湿度、光照、设备状态）
 * @param {string} greenhouseId 大棚ID
 * @returns {Promise<Object>} 包含 Temperature, Humidity, Luminance, LightStatus, MotorStatus, timestamp 等字段
 */
export async function getSensorData(greenhouseId) {
  return http.post('/sensor/request', {
    action: 'request_data',
    greenhouseId
  });
}

/**
 * 设备控制（开关灯光或电机）
 * @param {string} greenhouseId 大棚ID
 * @param {string} device 设备类型: 'Light' 或 'Motor'
 * @param {boolean} turnOn true: 开启, false: 关闭
 * @returns {Promise<Object>}
 */
export async function controlDevice(greenhouseId, device, turnOn) {
  return http.post('/device/command', null, {
    params: { greenhouseId, device, turnOn }
  });
}

/**
 * 获取历史数据（按小时聚合）
 * @param {string} greenhouseId 大棚ID
 * @param {string} startTime 开始时间 (ISO 8601)
 * @param {string} endTime 结束时间 (ISO 8601)
 * @returns {Promise<Object>} 包含 data 数组，每项有 time, avg_temperature, avg_humidity, avg_luminance
 */
export async function getHistoryData(greenhouseId, startTime, endTime, interval = 'hour') {
  const url = `/sensor/history?greenhouseId=${encodeURIComponent(greenhouseId)}&startTime=${encodeURIComponent(startTime)}&endTime=${encodeURIComponent(endTime)}&interval=${encodeURIComponent(interval)}`;
  return http.get(url);
}

/**
 * 获取多大棚总览（所有大棚最新数据）
 * @returns {Promise<Object>} 包含 data 数组
 */
export async function getOverview() {
  return http.get('/overview');
}

// ==================== 设备绑定管理 ====================

/**
 * 获取指定大棚的设备列表
 * @param {string} greenhouseId 大棚ID
 * @returns {Promise<Object>} 包含 data 数组，每项有 deviceId, name, deviceType, status, lastSeen 等
 */
export async function getDeviceList(greenhouseId) {
  return http.get(`/device/list?greenhouseId=${encodeURIComponent(greenhouseId)}`);
}

/**
 * 绑定设备（添加新设备到大棚）
 * @param {string} deviceId 设备唯一标识
 * @param {string} greenhouseId 大棚ID
 * @param {string} deviceType 设备类型: 'sensor' 或 'actuator'
 * @param {string} name 设备显示名称
 * @param {string} location 设备位置描述（可选）
 * @returns {Promise<Object>}
 */
export async function bindDevice(deviceId, greenhouseId, deviceType, name, location = '') {
  return http.post('/device/bind', {
    deviceId,
    greenhouseId,
    deviceType,
    name,
    location
  });
}

/**
 * 解绑设备（删除设备）
 * @param {string} deviceId 设备ID
 * @returns {Promise<Object>}
 */
export async function unbindDevice(deviceId) {
  return http.delete(`/device/unbind?deviceId=${encodeURIComponent(deviceId)}`);
}

// ==================== 阈值告警 ====================

/**
 * 获取所有阈值告警规则列表
 * @returns {Promise<Object>} 包含 data 数组
 */
export async function getThresholdList() {
  return http.get('/threshold/list');
}

/**
 * 保存或更新阈值告警规则
 * @param {Object} rule 规则对象，包含 greenhouseId, indicator, minValue, maxValue, enable, 可选 ruleId
 * @returns {Promise<Object>}
 */
export async function saveThresholdRule(rule) {
  return http.post('/threshold', rule);
}

/**
 * 删除阈值告警规则
 * @param {string} ruleId 规则ID
 * @returns {Promise<Object>}
 */
export async function deleteThresholdRule(ruleId) {
  return http.post('/threshold/delete', { ruleId });
}

// ==================== 定时控制 ====================

/**
 * 获取所有定时控制规则列表
 * @returns {Promise<Object>} 包含 data 数组
 */
export async function getTimerList() {
  return http.get('/timer/list');
}

/**
 * 保存或更新定时控制规则
 * @param {Object} rule 规则对象，包含 greenhouseId, device, action, executeTime, enable, description, 可选 timerId
 * @returns {Promise<Object>}
 */
export async function saveTimerRule(rule) {
  return http.post('/timer/rule', rule);
}

/**
 * 删除定时控制规则
 * @param {string} timerId 规则ID
 * @returns {Promise<Object>}
 */
export async function deleteTimerRule(timerId) {
  return http.post('/timer/delete', { timerId });
}

// ==================== 联动控制 ====================

/**
 * 获取所有联动控制规则列表
 * @returns {Promise<Object>} 包含 data 数组
 */
export async function getLinkageList() {
  return http.get('/linkage/list');
}

/**
 * 保存或更新联动控制规则
 * @param {Object} rule 规则对象，包含 greenhouseId, condition, actions, enable, description, 可选 linkageId
 * @returns {Promise<Object>}
 */
export async function saveLinkageRule(rule) {
  return http.post('/linkage/rule', rule);
}

/**
 * 删除联动控制规则
 * @param {string} linkageId 规则ID
 * @returns {Promise<Object>}
 */
export async function deleteLinkageRule(linkageId) {
  return http.post('/linkage/delete', { linkageId });
}

/**
 * 查询联动规则执行日志
 * @param {Object} params 查询参数 { greenhouseId?, startTime, endTime, linkageId? }
 * @returns {Promise<Object>} 包含 data 数组
 */
export async function getLinkageLogs(params) {
  const query = new URLSearchParams();
  if (params.greenhouseId) query.append('greenhouseId', params.greenhouseId);
  if (params.startTime) query.append('startTime', params.startTime);
  if (params.endTime) query.append('endTime', params.endTime);
  if (params.linkageId) query.append('linkageId', params.linkageId);
  const url = `/linkage/log?${query.toString()}`;
  return http.get(url);
}

// ==================== 人脸识别 ====================

export async function registerFace(file, name, age) {
  const formData = new FormData();
  formData.append('file', file);
  formData.append('name', name);
  if (age) formData.append('age', age);
  return http.post('/face/register', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  });
}

export async function loginFace(file) {
  const formData = new FormData();
  formData.append('file', file);
  return http.post('/face/login', formData, {
    headers: { 'Content-Type': 'multipart/form-data' }
  });
}

// ==================== 账号认证 ====================

export async function sendVerifyCode(email) {
  return http.post('/auth/send-code', { email });
}

export async function verifyCode(email, code) {
  return http.post('/auth/verify-code', { email, code });
}

export async function registerAccount(username, email, password, nickname, captchaId, captchaAnswer) {
  return http.post('/auth/register', { username, email, password, nickname, captchaId, captchaAnswer });
}

export async function loginAccount(username, password, captchaId, captchaAnswer) {
  return http.post('/auth/login', { username, password, captchaId, captchaAnswer });
}

export async function sendCodeWithCaptcha(email, captchaId, captchaAnswer) {
  return http.post('/auth/send-code', { email, captchaId, captchaAnswer });
}

export async function resetPassword(email, code, newPassword) {
  return http.post('/auth/reset-password', { email, code, newPassword });
}

export async function updateProfile(data) {
  return http.put('/auth/profile', data);
}

// ==================== 人脸管理 ====================

export async function getFaceList() {
  return http.get('/face/list');
}

export async function removeFace(faceId) {
  return http.post('/face/remove', null, { params: { faceId } });
}

// ==================== 审计日志 ====================

export async function getAuditLogs(params) {
  const query = new URLSearchParams();
  if (params.type) query.append('type', params.type);
  if (params.username) query.append('username', params.username);
  if (params.startTime) query.append('startTime', params.startTime);
  if (params.endTime) query.append('endTime', params.endTime);
  query.append('page', params.page || 1);
  query.append('size', params.size || 20);
  return http.get(`/audit/list?${query.toString()}`);
}

// ==================== 告警管理 ====================

export async function getWarningList(params) {
  const query = new URLSearchParams();
  if (params.status) query.append('status', params.status);
  if (params.deviceName) query.append('deviceName', params.deviceName);
  query.append('page', params.page || 1);
  query.append('size', params.size || 20);
  return http.get(`/warning/list?${query.toString()}`);
}

export async function acknowledgeWarning(id) {
  return http.put(`/warning/${id}/acknowledge`);
}

export async function resolveWarning(id) {
  return http.put(`/warning/${id}/resolve`);
}

// ==================== 管理员 ====================

export async function getAdminUsers(params) {
  const query = new URLSearchParams();
  if (params.username) query.append('username', params.username);
  if (params.role) query.append('role', params.role);
  query.append('page', params.page || 1);
  query.append('size', params.size || 20);
  return http.get(`/admin/users?${query.toString()}`);
}

export async function updateAdminRole(userId, role) {
  return http.put(`/admin/users/${userId}/role`, { role });
}

export async function updateAdminStatus(userId, body) {
  return http.put(`/admin/users/${userId}/status`, body);
}

export async function deleteAdminUser(userId) {
  return http.delete(`/admin/users/${userId}`);
}

// ==================== 通知配置 ====================

export async function getNotificationConfigs() {
  return http.get('/notification/list');
}

export async function saveNotificationConfig(config) {
  return http.post('/notification/save', config);
}

export async function deleteNotificationConfig(id) {
  return http.delete(`/notification/${id}`);
}

// ==================== 数据导出 ====================

export function getExportUrl(greenhouseId, startTime, endTime, format = 'csv') {
  return `${http.defaults.baseURL}/sensor/export?greenhouseId=${encodeURIComponent(greenhouseId)}&startTime=${encodeURIComponent(startTime)}&endTime=${encodeURIComponent(endTime)}&format=${format}`;
}

// ==================== 数据报表 ====================

export async function getReportSummary(greenhouseId, period = 'daily') {
  return http.get(`/report/summary?greenhouseId=${encodeURIComponent(greenhouseId)}&period=${period}`);
}