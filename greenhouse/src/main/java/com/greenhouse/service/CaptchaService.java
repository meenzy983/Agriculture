package com.greenhouse.service;

public interface CaptchaService {

    Result generate();

    boolean verify(String captchaId, String answer);

    /** 验证码结果：{ captchaId, image: "data:image/png;base64,..." } */
    record Result(String id, String image) {}
}
