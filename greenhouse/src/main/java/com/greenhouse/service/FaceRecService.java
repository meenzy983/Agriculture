package com.greenhouse.service;

import ai.djl.modality.cv.Image;
import cn.smartjavaai.common.cv.SmartImageFactory;
import cn.smartjavaai.common.entity.DetectionInfo;
import cn.smartjavaai.common.entity.DetectionResponse;
import cn.smartjavaai.common.entity.R;
import cn.smartjavaai.common.entity.face.FaceSearchResult;
import cn.smartjavaai.common.entity.face.LivenessResult;
import cn.smartjavaai.common.enums.face.LivenessStatus;
import cn.smartjavaai.face.entity.FaceRegisterInfo;
import cn.smartjavaai.face.entity.FaceSearchParams;
import cn.smartjavaai.face.model.facedect.FaceDetModel;
import cn.smartjavaai.face.model.facerec.FaceRecModel;
import cn.smartjavaai.face.model.liveness.LivenessDetModel;
import com.alibaba.fastjson.JSONObject;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import javax.annotation.PostConstruct;
import java.io.InputStream;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static cn.smartjavaai.common.entity.R.*;

@Slf4j
@Service
public class FaceRecService {

    private FaceRecModel faceRecModel;
    private FaceDetModel faceDetModel;
    //@Autowired private FaceRecModel faceRecModel;
    private LivenessDetModel livenessDetModel;



    @Value("${face.det.model.path:E:/models/mtcnn}")
    private String detModelPath;

    @Value("${face.rec.model.path:E:/models/InsightFace/model_ir_se50.pt}")
    private String recModelPath;

    /**
     * 项目启动时初始化识别模型和本地特征库
     */

//    @PostConstruct
//    public void initModel() {
//        log.info("正在初始化人脸识别模型与 SQLite 特征库...");
//        SmartImageFactory.setEngine(SmartImageFactory.Engine.OPENCV);
//
//        // 1. 初始化人脸检测模型 (这里使用均衡模型MTCNN)
//        FaceDetConfig detConfig = new FaceDetConfig();
//        detConfig.setModelEnum(FaceDetModelEnum.MTCNN);
//        detConfig.setModelPath(detModelPath);
//        detConfig.setConfidenceThreshold(0.5f);
//        detConfig.setNmsThresh(FaceDetectConstant.NMS_THRESHOLD);
//        FaceDetModel detModel = FaceDetModelFactory.getInstance().getModel(detConfig);
//
//        // 2. 初始化人脸识别模型
//        FaceRecConfig recConfig = new FaceRecConfig();
//        recConfig.setModelEnum(FaceRecModelEnum.INSIGHT_FACE_IRSE50_MODEL);
//        recConfig.setModelPath(recModelPath);
//        recConfig.setCropFace(true);
//        recConfig.setAlign(true); // 开启对齐提升精度
//        recConfig.setDevice(DeviceEnum.CPU);
//        recConfig.setDetectModel(detModel);
//
//        // 3. 配置本地 SQLite 向量数据库 (避免了外部 Milvus 连接超时问题)
//        SQLiteConfig sqliteConfig = new SQLiteConfig();
//        sqliteConfig.setSimilarityType(SimilarityType.IP);
//        recConfig.setVectorDBConfig(sqliteConfig);
//
//        this.faceRecModel = FaceRecModelFactory.getInstance().getModel(recConfig);
//
//        // 阻塞等待数据库加载完成
//        while (!faceRecModel.isLoadFaceCompleted()) {
//            try {
//                Thread.sleep(100);
//            } catch (InterruptedException e) {
//                log.error("等待人脸库加载中断", e);
//            }
//        }
//        log.info("人脸识别模型与特征库初始化完成！");
//    }
    @PostConstruct
    public void initAiModels() {
        System.out.println("====== 开始加载 AI 模型 ======");

        // 【1. 加载人脸检测模型】
        try {
            cn.smartjavaai.face.config.FaceDetConfig detConfig = new cn.smartjavaai.face.config.FaceDetConfig();
            detConfig.setModelEnum(cn.smartjavaai.face.enums.FaceDetModelEnum.MTCNN);
            detConfig.setModelPath("E:/models/mtcnn");
            this.faceDetModel = cn.smartjavaai.face.factory.FaceDetModelFactory.getInstance().getModel(detConfig);
            System.out.println("✅ 1. 人脸检测模型加载成功！");
        } catch (Exception e) {
            System.err.println("❌ 检测模型加载失败");
        }

        // 【2. 加载活体模型 (允许它报错，不影响别人)】
        try {
            cn.smartjavaai.face.config.LivenessConfig livenessConfig = new cn.smartjavaai.face.config.LivenessConfig();
            livenessConfig.setModelEnum(cn.smartjavaai.face.enums.LivenessModelEnum.IIC_FL_MODEL);
            livenessConfig.setModelPath("E:/models/Liveness/IIC_Fl.onnx");
            livenessConfig.setDevice(cn.smartjavaai.common.enums.DeviceEnum.CPU);
            livenessConfig.setDetectModel(this.faceDetModel);
            this.livenessDetModel = cn.smartjavaai.face.factory.LivenessModelFactory.getInstance().getModel(livenessConfig);
            System.out.println("✅ 2. 活体检测模型加载成功！");
        } catch (Exception e) {
            System.err.println("⚠️ 活体模型加载失败 (先忽略，继续跑特征)");
        }

        // 【3. 加载特征提取与入库模型 (最关键的一步！)】
        try {
            cn.smartjavaai.face.config.FaceRecConfig recConfig = new cn.smartjavaai.face.config.FaceRecConfig();
            recConfig.setModelEnum(cn.smartjavaai.face.enums.FaceRecModelEnum.INSIGHT_FACE_IRSE50_MODEL);
            recConfig.setModelPath("E:/models/InsightFace/model_ir_se50.pt");
            recConfig.setCropFace(true);
            recConfig.setAlign(true);
            recConfig.setDevice(cn.smartjavaai.common.enums.DeviceEnum.CPU);
            recConfig.setDetectModel(this.faceDetModel);

            // 配置本地 SQLite 数据库用于存人脸
            cn.smartjavaai.face.vector.config.SQLiteConfig sqliteConfig = new cn.smartjavaai.face.vector.config.SQLiteConfig();
            sqliteConfig.setSimilarityType(cn.smartjavaai.common.enums.SimilarityType.IP);
            recConfig.setVectorDBConfig(sqliteConfig);

            this.faceRecModel = cn.smartjavaai.face.factory.FaceRecModelFactory.getInstance().getModel(recConfig);
            System.out.println("✅ 3. 特征识别入库模型加载成功！");
        } catch (Exception e) {
            System.err.println("❌ 特征模型加载失败");
        }

        System.out.println("====== AI 模型加载流程结束 ======");
    }
    //新加方法
    // 请确保你的 FaceRecService 顶部也导入了 import ai.djl.modality.cv.Image;
    public R<Float> featureComparison(Image image1, Image image2) {
        // 这里的 faceRecModel 是你 Service 里面初始化好的那个模型对象，直接调用它即可
        return faceRecModel.featureComparison(image1, image2);
    }

    /**
     * 1:1 人脸比对（判断两张照片是不是同一个人）
     */
    public Map<String, Object>  compareFace(MultipartFile file1, MultipartFile file2) throws Exception {
        Map<String, Object> result = new HashMap<>();
        try (InputStream is1 = file1.getInputStream(); InputStream is2 = file2.getInputStream()) {
            Image img1 = SmartImageFactory.getInstance().fromInputStream(is1);
            Image img2 = SmartImageFactory.getInstance().fromInputStream(is2);

            R<Float> similarResult = faceRecModel.featureComparison(img1, img2);

            if (similarResult.isSuccess()) {
                float score = similarResult.getData();
                result.put("success", true);
                result.put("score", score);
                // 阈值 0.62f 适用于 insight_face_irse50 模型
                result.put("isSamePerson", score >= 0.62f);
            } else {
                result.put("success", false);
                result.put("message", similarResult.getMessage());
            }
            return result;
        }
    }

    /**
     * 人脸注册（存入特征库）
     */
//    public R<String> registerFace(MultipartFile file, String name, String age) throws Exception {
//        try (InputStream is = file.getInputStream()) {
//            Image image = SmartImageFactory.getInstance().fromInputStream(is);
//
//            FaceRegisterInfo faceRegisterInfo = new FaceRegisterInfo();
//            // 将前端传来的姓名和年龄存入元数据
//            JSONObject metadataJson = new JSONObject();
//            metadataJson.put("name", name);
//            metadataJson.put("age", age);
//            faceRegisterInfo.setMetadata(metadataJson.toJSONString());
//
//            return faceRecModel.register(faceRegisterInfo, image);
//        }
//    }
    //@PostConstruct
    public R<String> registerFace(MultipartFile file, String name, String age) {
        try {
            // 1. 将前端传来的 MultipartFile 转为 SmartJavaAI 的 Image 对象
            Image image = SmartImageFactory.getInstance().fromInputStream(file.getInputStream());

            // ==========================================
            // ⚔️ 第一关：多目标检测与拦截
            // ==========================================
            // 调用人脸检测模型获取画面中的所有人脸
            R<DetectionResponse> detResult = faceDetModel.detect(image);

            if (!detResult.isSuccess() || detResult.getData().getDetectionInfoList() == null || detResult.getData().getDetectionInfoList().isEmpty()) {
                return fail(Status.valueOf("注册失败：未检测到人脸，请正视摄像头"));
            }

            // 【核心拦截逻辑】如果检测出的人脸数量大于 1，直接拒绝！
            if (detResult.getData().getDetectionInfoList().size() > 1) {
                return fail(Status.valueOf("注册失败：画面中存在多个人脸，请确保单人入镜！"));
            }

            // 拿到唯一的目标人脸信息 (框坐标等)
            DetectionInfo targetFaceInfo = detResult.getData().getDetectionInfoList().get(0);

            // ==========================================
            // 🛡️ 第二关：静默活体检测 (防照片/屏幕翻拍)
            // ==========================================
            cn.smartjavaai.common.entity.R<cn.smartjavaai.common.entity.face.LivenessResult> livenessResultR =
                    livenessDetModel.detect(image, targetFaceInfo.getDetectionRectangle());

            if (livenessResultR.isSuccess()) {
                cn.smartjavaai.common.entity.face.LivenessResult resultData = livenessResultR.getData();
                // 🌟 重点修正：从 Result 中取 Status，并判断是否为 LIVE
                if (resultData.getStatus() != cn.smartjavaai.common.enums.face.LivenessStatus.LIVE) {
                    return R.fail(Status.valueOf("注册失败：活体检测未通过，请勿使用照片或视频！"));
                }
            } else {
                return R.fail(Status.valueOf("注册失败：活体检测执行异常 - " + livenessResultR.getMessage()));
            }

            // ==========================================
            // 🧬 第三关：提取特征并入库
            // ==========================================
            // 只有单人且是真人，才提取特征 (直接复用您原本的逻辑)
            R<float[]> featureResult = faceRecModel.extractTopFaceFeature(image);
            if (!featureResult.isSuccess()) {
                return fail(Status.valueOf("注册失败：特征提取异常 " + featureResult.getMessage()));
            }

            // 构建入库信息
            FaceRegisterInfo registerInfo = new FaceRegisterInfo();
            JSONObject metadataJson = new JSONObject();
            metadataJson.put("name", name);
            metadataJson.put("age", age);
            registerInfo.setMetadata(metadataJson.toJSONString());

            // 存入 SQLite / Milvus (复用您 Demo 中的代码)
            R<String> registerR = faceRecModel.register(registerInfo, featureResult.getData());

            if (registerR.isSuccess()) {
                return ok("注册成功！人员ID：" + registerR.getData());
            } else {
                return fail(Status.valueOf("注册失败入库异常：" + registerR.getMessage()));
            }

        } catch (Exception e) {
            e.printStackTrace();
            throw new RuntimeException("注册流程发生异常", e);
        }
    }

    /**
     * 1:N 人脸搜索（从库里找出这张脸是谁）
     */
    public R<List<FaceSearchResult>> searchFace(MultipartFile file) throws Exception {
        try (InputStream is = file.getInputStream()) {
            Image image = SmartImageFactory.getInstance().fromInputStream(is);

            // 先提取单人脸特征
            R<float[]> featureResult = faceRecModel.extractTopFaceFeature(image);
            if (!featureResult.isSuccess()) {
                return fail(Status.valueOf("未在图片中检测到人脸：" + featureResult.getMessage()));
            }

            FaceSearchParams searchParams = new FaceSearchParams();
            searchParams.setTopK(1); // 找最相似的 1 个人

            List<FaceSearchResult> searchResults = faceRecModel.search(featureResult.getData(), searchParams);
            return ok(searchResults);
        }
    }
    /**
     * 人脸登录核心逻辑
     * 包含：单人脸检测 -> 活体检测 -> 1:N 特征搜索 -> 阈值拦截 -> 返回用户信息
     */
    public cn.smartjavaai.common.entity.R<Map<String, Object>> loginByFace(MultipartFile file) {
        try {
            Image image = SmartImageFactory.getInstance().fromInputStream(file.getInputStream());

            // ==========================================
            // ⚔️ 第一关：检测画面中是否只有一张人脸
            // ==========================================
            cn.smartjavaai.common.entity.R<DetectionResponse> detResult = faceDetModel.detect(image);
            if (!detResult.isSuccess() || detResult.getData().getDetectionInfoList() == null || detResult.getData().getDetectionInfoList().isEmpty()) {
                return R.fail(Status.valueOf("登录失败：未检测到人脸，请正视摄像头"));
            }
            if (detResult.getData().getDetectionInfoList().size() > 1) {
                return R.fail(Status.valueOf("登录失败：画面中存在多个人脸，请确保单人入镜！"));
            }

            DetectionInfo targetFaceInfo = detResult.getData().getDetectionInfoList().get(0);

            // ==========================================
            // 🛡️ 第二关：活体检测 (严防拿照片或手机视频骗过系统)
            // ==========================================
            cn.smartjavaai.common.entity.R<LivenessResult> livenessResultR =
                    livenessDetModel.detect(image, targetFaceInfo.getDetectionRectangle());

            if (!livenessResultR.isSuccess() || livenessResultR.getData().getStatus() != LivenessStatus.LIVE) {
                return R.fail(Status.valueOf("登录拒绝：活体检测未通过，请勿使用照片或视频伪造！"));
            }

            // ==========================================
            // 🧬 第三关：提取特征并在数据库中进行 1:N 搜索
            // ==========================================
            cn.smartjavaai.common.entity.R<float[]> featureResult = faceRecModel.extractTopFaceFeature(image);
            if (!featureResult.isSuccess()) {
                return R.fail(Status.valueOf("登录失败：特征提取异常"));
            }

            FaceSearchParams searchParams = new FaceSearchParams();
            searchParams.setTopK(1); // 只需要找最像的那1个人

            List<FaceSearchResult> searchResults = faceRecModel.search(featureResult.getData(), searchParams);

            if (searchResults == null || searchResults.isEmpty()) {
                return R.fail(Status.valueOf("登录失败：系统查无此人，请先注册！"));
            }

            // ==========================================
            // ⚖️ 第四关：相似度阈值判定 (最关键的一步)
            // ==========================================
            FaceSearchResult topMatch = searchResults.get(0);

            // InsightFace 模型的推荐阈值大概在 0.60 ~ 0.62 之间。低于这个分数说明哪怕是最像的人，其实也不是本人。
            if (topMatch.getSimilarity() < 0.62f) {
                log.warn("人脸匹配度过低: {}，拒绝登录", topMatch.getSimilarity());
                return R.fail(Status.valueOf("登录失败：人脸不匹配 (未注册或识别度过低)"));
            }

            // ==========================================
            // 🎉 登录成功：组装 Token 或返回用户信息
            // ==========================================
            // 从注册时存入的 metadata 中解析出用户名
            JSONObject metadata = JSONObject.parseObject(topMatch.getMetadata());
            String username = metadata.getString("name");

            Map<String, Object> loginData = new HashMap<>();
            loginData.put("username", username);
            loginData.put("score", topMatch.getSimilarity());
            loginData.put("faceId", topMatch.getId());
            // TODO: 在这里结合你自己的系统逻辑，生成 JWT Token 返回给前端
            // 💡 调用咱们之前写好的 JwtUtils 工具类，为你颁发真正的令牌！
            String realToken = com.greenhouse.util.JwtUtils.createToken(username, topMatch.getId());
            loginData.put("token", realToken);

            log.info("用户 [{}] 人脸登录成功，匹配度：{}", username, topMatch.getSimilarity());
            return R.ok(loginData);

        } catch (Exception e) {
            log.error("人脸登录流程异常", e);
            return R.fail(Status.valueOf("系统执行异常，请稍后重试"));
        }
    }
}