package com.greenhouse.service;

import ai.djl.modality.cv.Image;
import cn.smartjavaai.common.entity.R;
import org.springframework.web.multipart.MultipartFile;

import java.util.Map;

public interface FaceRecService {

    void initAiModels();

    R<Float> featureComparison(Image image1, Image image2);

    Map<String, Object> compareFace(MultipartFile file1, MultipartFile file2) throws Exception;

    Map<String, Object> registerFace(MultipartFile file, String name, String age);

    Map<String, Object> searchFace(MultipartFile file);

    Map<String, Object> loginByFace(MultipartFile file);

    Map<String, Object> removeFace(String faceId, Long currentUserId, String tokenFaceId);
}
