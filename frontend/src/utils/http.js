// src/utils/http.js
import axios from 'axios';

// 使用相对路径
const BASE_URL = '/api';

// 创建 axios 实例
const http = axios.create({
  baseURL: BASE_URL,
  timeout: 10000, // 10秒超时
  headers: {
    'Content-Type': 'application/json',
  },
});

// 请求拦截器：在请求发送前添加 token
http.interceptors.request.use(
  (config) => {
    const token = localStorage.getItem('token');
    // 排除不需要 token 的接口
    const skipAuthUrls = ['/face/register', '/face/login', '/auth/send-code', '/auth/verify-code', '/auth/register', '/auth/login'];
    const shouldSkip = skipAuthUrls.includes(config.url);
    if (token && !shouldSkip) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => Promise.reject(error)
);

// 响应拦截器：统一处理错误码和网络错误
http.interceptors.response.use(
  (response) => {
    const res = response.data;
    // 兼容后端返回 code = 0 或 200 或 success = true 的情况
    const isSuccess = (res.code === 0) || (res.code === 200) || (res.success === true);
    if (!isSuccess) {
      console.error(`接口错误: ${res.message || '未知错误'}`);
      return Promise.reject(new Error(res.message || '请求失败'));
    }
    return res;
  },
  (error) => {
    // 网络错误或超时
    if (error.response) {
      // 服务器返回了错误状态码（如 404, 500）
      console.error(`HTTP ${error.response.status}: ${error.response.statusText}`);
      if (error.response.status === 401) {
        // 未授权，清除 token 并跳转登录
        localStorage.removeItem('token');
        localStorage.removeItem('username');
        localStorage.removeItem('faceId');
        localStorage.removeItem('userId');
        window.location.href = '/login';
      }
    } else if (error.request) {
      console.error('网络错误，请检查网络连接');
    } else {
      console.error(error.message);
    }
    return Promise.reject(error);
  }
);

export default http;