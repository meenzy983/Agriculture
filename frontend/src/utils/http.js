// src/utils/http.js
import axios from 'axios';

// 使用相对路径
const BASE_URL = '/api';

// 统一的成功响应状态码
const SUCCESS_CODES = [0, 200];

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
    const skipAuthUrls = ['/face/login', '/auth/send-code', '/auth/verify-code', '/auth/register', '/auth/login'];
    const shouldSkip = skipAuthUrls.includes(config.url);
    if (token && !shouldSkip) {
      config.headers.Authorization = `Bearer ${token}`;
    }
    return config;
  },
  (error) => {
    console.error('Request error:', error);
    return Promise.reject(error);
  }
);

// 响应拦截器：统一处理错误码和网络错误
http.interceptors.response.use(
  (response) => {
    const res = response.data;

    // 统一成功判断逻辑
    const isSuccess = SUCCESS_CODES.includes(res.code) || res.success === true;

    if (!isSuccess) {
      const errorMsg = res.message || res.msg || '请求失败';
      console.error(`API error: ${errorMsg}`, res);
      return Promise.reject(new Error(errorMsg));
    }

    return res;
  },
  (error) => {
    // 统一错误处理
    let errorMessage = '网络错误，请检查网络连接';

    if (error.response) {
      // 服务器返回了错误状态码（如 404, 500）
      const status = error.response.status;
      const data = error.response.data;
      const statusMessages = {
        400: '请求参数错误',
        401: '未授权，请重新登录',
        403: '拒绝访问',
        404: '请求的资源不存在',
        500: '服务器内部错误',
        502: '网关错误',
        503: '服务不可用',
        504: '网关超时'
      };

      errorMessage = data?.message || data?.msg || statusMessages[status] || `HTTP ${status}`;

      console.error(`HTTP ${status}: ${errorMessage}`);

      if (status === 401) {
        // 未授权，清除 token 并跳转登录
        localStorage.removeItem('token');
        localStorage.removeItem('username');
        localStorage.removeItem('faceId');
        localStorage.removeItem('userId');
        window.location.href = '/login';
      }
    } else if (error.request) {
      // 请求已发出但没有收到响应
      console.error('Network error: No response received');
      errorMessage = '网络连接失败，请检查网络';
    } else {
      // 请求配置错误
      console.error('Request config error:', error.message);
      errorMessage = error.message || '请求配置错误';
    }

    // 创建统一的错误对象
    const enhancedError = new Error(errorMessage);
    enhancedError.originalError = error;
    enhancedError.isNetworkError = !error.response;

    return Promise.reject(enhancedError);
  }
);

// 便捷的 GET 请求方法
http.get = function(url, config = {}) {
  return this.request({ method: 'GET', url, ...config });
};

// 便捷的 POST 请求方法
http.post = function(url, data = null, config = {}) {
  return this.request({ method: 'POST', url, data, ...config });
};

// 便捷的 PUT 请求方法
http.put = function(url, data = null, config = {}) {
  return this.request({ method: 'PUT', url, data, ...config });
};

// 便捷的 DELETE 请求方法
http.delete = function(url, config = {}) {
  return this.request({ method: 'DELETE', url, ...config });
};

export default http;