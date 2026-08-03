package com.greenhouse.service;

import java.util.Map;

public interface UserAuthService {

    Map<String, Object> sendVerifyCode(String email, String captchaId, String captchaAnswer);

    boolean verifyCode(String email, String code);

    Map<String, Object> register(String username, String email, String password, String nickname,
                                 String code, String captchaId, String captchaAnswer);

    Map<String, Object> login(String username, String password, String captchaId, String captchaAnswer);

    Map<String, Object> updateProfile(Long userId, String nickname, String oldPassword, String newPassword);

    Map<String, Object> resetPassword(String email, String code, String newPassword);
}
