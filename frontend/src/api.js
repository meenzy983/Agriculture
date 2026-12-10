// src/api.js
import http from './utils/http';

/** 获取图形验证码 */
export async function getCaptcha() {
  return http.get('/captcha');
}

/** 校验图形验证码 */
export async function verifyCaptcha(captchaId, answer) {
  return http.post('/captcha/verify', { captchaId, answer });
}

// ==================== 温室与传感器接口 ====================

export async function fetchGreenhouses() {
  const res = await http.get('/overview');
  return (res.data || []).map(item => ({
    greenhouseId: item.greenhouseId,
    name: item.name
  }));
}

export async function getOverview() {
  return http.get('/overview');
}

export async function getSensorData(greenhouseId) {
  return http.post('/sensor/request', {
    action: 'request_data',
    greenhouseId
  });
}

export async function controlDevice(greenhouseId, device, turnOn) {
  return http.post('/device/command', null, {
    params: { greenhouseId, device, turnOn }
  });
}

export async function getHistoryData(greenhouseId, startTime, endTime, interval = 'hour') {
  const url = `/sensor/history?greenhouseId=${encodeURIComponent(greenhouseId)}&startTime=${encodeURIComponent(startTime)}&endTime=${encodeURIComponent(endTime)}&interval=${encodeURIComponent(interval)}`;
  return http.get(url);
}

export function getExportUrl(greenhouseId, startTime, endTime, format = 'csv') {
  return `${http.defaults.baseURL}/sensor/export?greenhouseId=${encodeURIComponent(greenhouseId)}&startTime=${encodeURIComponent(startTime)}&endTime=${encodeURIComponent(endTime)}&format=${format}`;
}

export async function getReportSummary(greenhouseId, period = 'daily') {
  return http.get(`/report/summary?greenhouseId=${encodeURIComponent(greenhouseId)}&period=${period}`);
}

// ==================== 设备绑定管理 ====================

export async function getDeviceList(greenhouseId = '') {
  const suffix = greenhouseId ? `?greenhouseId=${encodeURIComponent(greenhouseId)}` : '';
  return http.get(`/device/list${suffix}`);
}

export async function bindDevice(deviceId, greenhouseId, deviceType, name, location = '') {
  return http.post('/device/bind', {
    deviceId,
    greenhouseId,
    deviceType,
    name,
    location
  });
}

export async function unbindDevice(deviceId) {
  return http.delete(`/device/unbind?deviceId=${encodeURIComponent(deviceId)}`);
}

// ==================== 阈值告警规则 ====================

export async function getThresholdList(greenhouseId = '') {
  const suffix = greenhouseId ? `?greenhouseId=${encodeURIComponent(greenhouseId)}` : '';
  return http.get(`/threshold/list${suffix}`);
}

export async function saveThresholdRule(rule) {
  return http.post('/threshold', rule);
}

export async function deleteThresholdRule(ruleId) {
  return http.post('/threshold/delete', { ruleId });
}

// ==================== 定时控制 ====================

export async function getTimerList() {
  return http.get('/timer/list');
}

export async function saveTimerRule(rule) {
  return http.post('/timer/rule', rule);
}

export async function deleteTimerRule(timerId) {
  return http.post('/timer/delete', { timerId });
}

// ==================== 联动控制 ====================

export async function getLinkageList() {
  return http.get('/linkage/list');
}

export async function saveLinkageRule(rule) {
  return http.post('/linkage/rule', rule);
}

export async function deleteLinkageRule(linkageId) {
  return http.post('/linkage/delete', { linkageId });
}

export async function getLinkageLogs(params) {
  const query = new URLSearchParams();
  if (params.greenhouseId) query.append('greenhouseId', params.greenhouseId);
  if (params.startTime) query.append('startTime', params.startTime);
  if (params.endTime) query.append('endTime', params.endTime);
  if (params.linkageId) query.append('linkageId', params.linkageId);
  return http.get(`/linkage/log?${query.toString()}`);
}

// ==================== 人脸识别 ====================

export async function registerFace(file, name, age) {
  const formData = new FormData();
  formData.append('file', file);
  formData.append('name', name);
  if (age !== undefined && age !== null && age !== '') formData.append('age', age);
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

export async function getFaceList() {
  return http.get('/face/list');
}

export async function removeFace(faceId) {
  return http.post('/face/remove', null, { params: { faceId } });
}

// ==================== 账号认证 ====================

export async function sendVerifyCode(email) {
  return http.post('/auth/send-code', { email });
}

export async function sendCodeWithCaptcha(email, captchaId, captchaAnswer) {
  return http.post('/auth/send-code', { email, captchaId, captchaAnswer });
}

export async function verifyCode(email, code) {
  return http.post('/auth/verify-code', { email, code });
}

export async function registerAccount(username, email, password, nickname, code, captchaId, captchaAnswer) {
  return http.post('/auth/register', { username, email, password, nickname, code, captchaId, captchaAnswer });
}

export async function loginAccount(username, password, captchaId, captchaAnswer) {
  return http.post('/auth/login', { username, password, captchaId, captchaAnswer });
}

export async function resetPassword(email, code, newPassword) {
  return http.post('/auth/reset-password', { email, code, newPassword });
}

export async function updateProfile(data) {
  return http.put('/auth/profile', data);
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

export async function getWarningList(params = {}) {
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
