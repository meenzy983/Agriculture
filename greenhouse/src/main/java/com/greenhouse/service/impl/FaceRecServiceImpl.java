package com.greenhouse.service.impl;
import com.greenhouse.service.FaceRecService;

import ai.djl.modality.cv.Image;
import cn.smartjavaai.common.cv.SmartImageFactory;
import cn.smartjavaai.common.entity.DetectionInfo;
import cn.smartjavaai.common.entity.DetectionResponse;
import cn.smartjavaai.common.entity.R;
import com.greenhouse.entity.FaceInfo;
import cn.smartjavaai.common.entity.face.FaceSearchResult;
import cn.smartjavaai.common.entity.face.LivenessResult;
import cn.smartjavaai.common.enums.face.LivenessStatus;
import cn.smartjavaai.face.entity.FaceRegisterInfo;
import cn.smartjavaai.face.entity.FaceSearchParams;
import cn.smartjavaai.face.model.facedect.FaceDetModel;
import cn.smartjavaai.face.model.facerec.FaceRecModel;
import cn.smartjavaai.face.model.liveness.LivenessDetModel;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.greenhouse.mapper.FaceInfoMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.PostConstruct;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Slf4j
@Service
public class FaceRecServiceImpl implements FaceRecService {

    private FaceRecModel faceRecModel;
    private FaceDetModel faceDetModel;
    private LivenessDetModel livenessDetModel;

    @Autowired
    private FaceInfoMapper faceInfoMapper;

    @Value("${face.det.model.path:/models/face/mtcnn}")
    private String detModelPath;

    @Value("${face.rec.model.path:/models/face/insightface/model_ir_se50.pt}")
    private String recModelPath;

    @Value("${face.liveness.model.path:/models/face/liveness/IIC_Fl.onnx}")
    private String livenessModelPath;

    @PostConstruct
    @Override
    public void initAiModels() {
        log.info("====== 开始加载 AI 模型 ======");

        try {
            cn.smartjavaai.face.config.FaceDetConfig detConfig = new cn.smartjavaai.face.config.FaceDetConfig();
            detConfig.setModelEnum(cn.smartjavaai.face.enums.FaceDetModelEnum.MTCNN);
            detConfig.setModelPath(detModelPath);
            this.faceDetModel = cn.smartjavaai.face.factory.FaceDetModelFactory.getInstance().getModel(detConfig);
            log.info("1. 人脸检测模型加载成功！");
        } catch (Exception e) {
            log.error("检测模型加载失败", e);
        }

        try {
            cn.smartjavaai.face.config.LivenessConfig livenessConfig = new cn.smartjavaai.face.config.LivenessConfig();
            livenessConfig.setModelEnum(cn.smartjavaai.face.enums.LivenessModelEnum.IIC_FL_MODEL);
            livenessConfig.setModelPath(livenessModelPath);
            livenessConfig.setDevice(cn.smartjavaai.common.enums.DeviceEnum.CPU);
            livenessConfig.setDetectModel(this.faceDetModel);
            this.livenessDetModel = cn.smartjavaai.face.factory.LivenessModelFactory.getInstance().getModel(livenessConfig);
            log.info("2. 活体检测模型加载成功！");
        } catch (Exception e) {
            log.warn("活体模型加载失败 (先忽略，继续跑特征)", e);
        }

        try {
            cn.smartjavaai.face.config.FaceRecConfig recConfig = new cn.smartjavaai.face.config.FaceRecConfig();
            recConfig.setModelEnum(cn.smartjavaai.face.enums.FaceRecModelEnum.INSIGHT_FACE_IRSE50_MODEL);
            recConfig.setModelPath(recModelPath);
            recConfig.setCropFace(true);
            recConfig.setAlign(true);
            recConfig.setDevice(cn.smartjavaai.common.enums.DeviceEnum.CPU);
            recConfig.setDetectModel(this.faceDetModel);

            cn.smartjavaai.face.vector.config.SQLiteConfig sqliteConfig = new cn.smartjavaai.face.vector.config.SQLiteConfig();
            sqliteConfig.setSimilarityType(cn.smartjavaai.common.enums.SimilarityType.IP);
            recConfig.setVectorDBConfig(sqliteConfig);

            this.faceRecModel = cn.smartjavaai.face.factory.FaceRecModelFactory.getInstance().getModel(recConfig);
            log.info("3. 特征识别入库模型加载成功！");
        } catch (Exception e) {
            log.error("特征模型加载失败", e);
        }

        log.info("====== AI 模型加载流程结束 ======");
    }

    @Override
    public R<Float> featureComparison(Image image1, Image image2) {
        return faceRecModel.featureComparison(image1, image2);
    }

    @Override
    public Map<String, Object> compareFace(MultipartFile file1, MultipartFile file2) throws Exception {
        Map<String, Object> result = new HashMap<>();
        try (InputStream is1 = file1.getInputStream(); InputStream is2 = file2.getInputStream()) {
            Image img1 = SmartImageFactory.getInstance().fromInputStream(is1);
            Image img2 = SmartImageFactory.getInstance().fromInputStream(is2);

            R<Float> similarResult = faceRecModel.featureComparison(img1, img2);

            if (similarResult.isSuccess()) {
                float score = similarResult.getData();
                result.put("success", true);
                result.put("score", score);
                result.put("isSamePerson", score >= 0.75f);
            } else {
                result.put("success", false);
                result.put("message", similarResult.getMessage());
            }
            return result;
        }
    }

    @Override
    public Map<String, Object> registerFace(MultipartFile file, String name, String age) {
        try {
            Image image = SmartImageFactory.getInstance().fromInputStream(file.getInputStream());
            R<DetectionResponse> detResult = faceDetModel.detect(image);

            if (!detResult.isSuccess() || detResult.getData().getDetectionInfoList() == null || detResult.getData().getDetectionInfoList().isEmpty()) {
                return apiResult(500, "注册失败：未检测到人脸，请正视摄像头", null);
            }
            if (detResult.getData().getDetectionInfoList().size() > 1) {
                return apiResult(500, "注册失败：画面中存在多个人脸，请确保单人入镜！", null);
            }

            DetectionInfo targetFaceInfo = detResult.getData().getDetectionInfoList().get(0);
            R<LivenessResult> livenessResultR = livenessDetModel.detect(image, targetFaceInfo.getDetectionRectangle());

            if (livenessResultR.isSuccess()) {
                if (livenessResultR.getData().getStatus() != LivenessStatus.LIVE) {
                    return apiResult(500, "注册失败：活体检测未通过，请勿使用照片或视频！", null);
                }
            } else {
                return apiResult(500, "注册失败：活体检测执行异常", null);
            }

            R<float[]> featureResult = faceRecModel.extractTopFaceFeature(image);
            if (!featureResult.isSuccess()) {
                return apiResult(500, "注册失败：特征提取异常 " + featureResult.getMessage(), null);
            }

            FaceRegisterInfo registerInfo = new FaceRegisterInfo();
            JSONObject metadataJson = new JSONObject();
            metadataJson.put("name", name);
            metadataJson.put("age", age);
            registerInfo.setMetadata(metadataJson.toJSONString());

            R<String> registerR = faceRecModel.register(registerInfo, featureResult.getData());

            if (registerR.isSuccess()) {
                String faceId = registerR.getData();
                FaceInfo entity = new FaceInfo();
                entity.setFaceId(faceId);
                entity.setUsername(name);
                try {
                    if (age != null && !age.isEmpty()) {
                        entity.setAge(Integer.parseInt(age));
                    }
                } catch (NumberFormatException ignored) {}

                faceInfoMapper.insert(entity);
                return apiResult(200, "success", "注册成功！人员ID：" + faceId);
            } else {
                return apiResult(500, "注册失败，底层 AI 入库异常：" + registerR.getMessage(), null);
            }
        } catch (Exception e) {
            log.error("注册异常", e);
            return apiResult(500, "注册流程发生系统异常：" + e.getMessage(), null);
        }
    }

    @Override
    public Map<String, Object> searchFace(MultipartFile file) {
        try (InputStream is = file.getInputStream()) {
            Image image = SmartImageFactory.getInstance().fromInputStream(is);
            R<float[]> featureResult = faceRecModel.extractTopFaceFeature(image);
            if (!featureResult.isSuccess()) {
                return apiResult(500, "未在图片中检测到人脸：" + featureResult.getMessage(), null);
            }

            FaceSearchParams searchParams = new FaceSearchParams();
            searchParams.setTopK(1);
            List<FaceSearchResult> searchResults = faceRecModel.search(featureResult.getData(), searchParams);
            return apiResult(200, "success", searchResults);
        } catch (Exception e) {
            return apiResult(500, "系统搜索异常", null);
        }
    }

    @Override
    public Map<String, Object> loginByFace(MultipartFile file) {
        try {
            Image image = SmartImageFactory.getInstance().fromInputStream(file.getInputStream());
            R<DetectionResponse> detResult = faceDetModel.detect(image);

            if (!detResult.isSuccess() || detResult.getData().getDetectionInfoList() == null || detResult.getData().getDetectionInfoList().isEmpty()) {
                return apiResult(500, "登录失败：未检测到人脸，请正视摄像头", null);
            }
            if (detResult.getData().getDetectionInfoList().size() > 1) {
                return apiResult(500, "登录失败：画面中存在多个人脸，请确保单人入镜！", null);
            }

            DetectionInfo targetFaceInfo = detResult.getData().getDetectionInfoList().get(0);
            R<LivenessResult> livenessResultR = livenessDetModel.detect(image, targetFaceInfo.getDetectionRectangle());

            if (!livenessResultR.isSuccess() || livenessResultR.getData().getStatus() != LivenessStatus.LIVE) {
                return apiResult(500, "登录拒绝：活体检测未通过，请勿使用照片伪造！", null);
            }

            R<float[]> featureResult = faceRecModel.extractTopFaceFeature(image);
            if (!featureResult.isSuccess()) {
                return apiResult(500, "登录失败：特征提取异常", null);
            }

            FaceSearchParams searchParams = new FaceSearchParams();
            searchParams.setTopK(1);
            List<FaceSearchResult> searchResults = faceRecModel.search(featureResult.getData(), searchParams);

            if (searchResults == null || searchResults.isEmpty()) {
                return apiResult(500, "登录失败：系统查无此人，请先注册！", null);
            }

            FaceSearchResult topMatch = searchResults.get(0);
            if (topMatch.getSimilarity() < 0.75f) {
                return apiResult(500, "登录失败：人脸不匹配 (未注册或识别度过低)", null);
            }

            LambdaQueryWrapper<FaceInfo> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(FaceInfo::getFaceId, topMatch.getId());
            FaceInfo user = faceInfoMapper.selectOne(queryWrapper);

            if (user == null) {
                return apiResult(500, "登录失败：底层特征库与业务数据库未对齐！", null);
            }

            String username = user.getUsername();
            Map<String, Object> loginData = new HashMap<>();
            loginData.put("username", username);
            loginData.put("score", topMatch.getSimilarity());
            loginData.put("faceId", topMatch.getId());
            loginData.put("token", com.greenhouse.util.JwtUtils.createToken(username, topMatch.getId()));

            return apiResult(200, "success", loginData);

        } catch (Exception e) {
            log.error("登录异常", e);
            return apiResult(500, "系统执行异常，请稍后重试", null);
        }
    }

    @Override
    public Map<String, Object> removeFace(String faceId, Long currentUserId, String tokenFaceId) {
        try {
            // 权限校验：管理员(userId=1) / 人脸token本人 / 该人脸归属者 才可删除；未登录一律拒绝
            boolean isAdmin = currentUserId != null && currentUserId == 1L;
            boolean isSelfByFace = currentUserId == null && tokenFaceId != null && tokenFaceId.equals(faceId);
            boolean isOwner = false;
            if (currentUserId != null && !isAdmin) {
                LambdaQueryWrapper<FaceInfo> ownerWrapper = new LambdaQueryWrapper<>();
                ownerWrapper.eq(FaceInfo::getFaceId, faceId)
                            .eq(FaceInfo::getUserId, currentUserId);
                isOwner = faceInfoMapper.selectCount(ownerWrapper) > 0;
            }
            if (!isAdmin && !isSelfByFace && !isOwner) {
                return apiResult(403, "无权限删除该人脸数据", null);
            }

            LambdaQueryWrapper<FaceInfo> queryWrapper = new LambdaQueryWrapper<>();
            queryWrapper.eq(FaceInfo::getFaceId, faceId);
            faceInfoMapper.delete(queryWrapper);

            faceRecModel.removeRegister(faceId);
            return apiResult(200, "success", "人员注销成功，已清理特征库及业务表记录");
        } catch (Exception e) {
            log.error("注销异常", e);
            return apiResult(500, "注销执行异常：" + e.getMessage(), null);
        }
    }

    private Map<String, Object> apiResult(int code, String message, Object data) {
        Map<String, Object> map = new HashMap<>();
        map.put("code", code);
        map.put("message", message);
        map.put("data", data);
        return map;
    }
}
