package com.nexloko.lkl.module.hotel.service.beancomm;

import cn.hutool.core.util.StrUtil;
import cn.hutool.crypto.digest.DigestUtil;
import com.nexloko.lkl.framework.common.util.json.JsonUtils;
import com.nexloko.lkl.module.hotel.config.BeancommOpenProperties;
import com.nexloko.lkl.module.hotel.service.beancomm.dto.BeancommCallbackResponseDTO;
import com.nexloko.lkl.module.hotel.service.beancomm.dto.BeancommDeviceNotifyDTO;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.Locale;
import java.util.Map;

/**
 * 翼数设备状态 / 透传回包通知处理。
 *
 * <p>当前阶段只打印 log.info，先确认对方真实推送内容是否符合预期；后续确认后再做解析入库。</p>
 */
@Slf4j
@Service
public class BeancommNotifyServiceImpl implements BeancommNotifyService {

    private static final String HEADER_TIMESTAMP = "X-Beancomm-Timestamp";
    private static final String HEADER_APP_ID = "X-Beancomm-AppId";
    private static final String HEADER_SIGNATURE = "X-Beancomm-Signature";

    private static final String CHANGE_PASSTHROUGH = "passthrough";
    private static final String CHANGE_PLUG_CARD = "plug_card";
    private static final String CHANGE_ON_OFF = "on_off";

    @Resource
    private BeancommOpenProperties beancommOpenProperties;

    @Override
    public BeancommCallbackResponseDTO handleDeviceNotify(BeancommDeviceNotifyDTO notifyDTO,
                                                          String rawBody,
                                                          HttpServletRequest request) {
        String timestamp = request.getHeader(HEADER_TIMESTAMP);
        String appId = request.getHeader(HEADER_APP_ID);
        String signature = request.getHeader(HEADER_SIGNATURE);

        try {
            log.info("[BeancommCallback][deviceNotify][收到翼数通知][timestamp={}, appId={}, signaturePresent={}, rawBody={}, notifyDTO={}]",
                    timestamp, appId, StrUtil.isNotBlank(signature), rawBody, JsonUtils.toJsonString(notifyDTO));

            verifySignatureIfNecessary(rawBody, timestamp, appId, signature);

            if (notifyDTO == null) {
                log.warn("[BeancommCallback][deviceNotify][通知实体为空][rawBody={}]", rawBody);
                return BeancommCallbackResponseDTO.fail("通知内容为空");
            }

            log.info("[BeancommCallback][deviceNotify][基础字段][hotelId={}, roomUuid={}, roomNo={}, deviceName={}, nickName={}, type={}, mac={}, subIndex={}, change={}]",
                    notifyDTO.getHotelId(),
                    notifyDTO.getRoomUuid(),
                    notifyDTO.getRoomNo(),
                    notifyDTO.getDeviceName(),
                    notifyDTO.getNickName(),
                    notifyDTO.getType(),
                    notifyDTO.getMac(),
                    notifyDTO.getSubIndex(),
                    JsonUtils.toJsonString(notifyDTO.getChange()));

            Map<String, Object> change = notifyDTO.getChange();
            if (change == null || change.isEmpty()) {
                log.warn("[BeancommCallback][deviceNotify][change为空][hotelId={}, roomUuid={}, roomNo={}, type={}, mac={}, rawBody={}]",
                        notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getRoomNo(), notifyDTO.getType(), notifyDTO.getMac(), rawBody);
                return BeancommCallbackResponseDTO.success();
            }

            Object passthroughValue = getChangeValue(change, CHANGE_PASSTHROUGH);
            if (passthroughValue != null && StrUtil.isNotBlank(String.valueOf(passthroughValue))) {
                handlePassthrough(notifyDTO, String.valueOf(passthroughValue), rawBody);
                return BeancommCallbackResponseDTO.success();
            }

            if (hasChangeKey(change, CHANGE_PLUG_CARD)
                    || hasChangeKey(change, CHANGE_ON_OFF)
                    || "plug_card".equalsIgnoreCase(notifyDTO.getType())) {
                handlePlugCardStatus(notifyDTO, rawBody);
                return BeancommCallbackResponseDTO.success();
            }

            handleNormalStatus(notifyDTO, rawBody);
            return BeancommCallbackResponseDTO.success();
        } catch (Exception ex) {
            log.error("[BeancommCallback][deviceNotify][处理翼数通知失败][timestamp={}, appId={}, signaturePresent={}, rawBody={}, error={}]",
                    timestamp, appId, StrUtil.isNotBlank(signature), rawBody, ex.getMessage(), ex);
            return BeancommCallbackResponseDTO.fail(ex.getMessage());
        }
    }

    /**
     * 验签。
     *
     * <p>翼数文档规则：Signature = MD5(raw + Timestamp + AppSecret)。</p>
     * <p>注意：raw 必须是原始请求体字符串，不能用 DTO 重新序列化后的 JSON。</p>
     */
    private void verifySignatureIfNecessary(String rawBody,
                                            String timestamp,
                                            String appId,
                                            String signature) {
        if (!Boolean.TRUE.equals(beancommOpenProperties.getCallbackVerifySignature())) {
            log.info("[BeancommCallback][verifySignature][已跳过验签][callbackVerifySignature=false]");
            return;
        }

        if (StrUtil.isBlank(rawBody)) {
            throw new IllegalArgumentException("翼数通知 rawBody 为空，无法验签");
        }
        if (StrUtil.isBlank(timestamp) || StrUtil.isBlank(appId) || StrUtil.isBlank(signature)) {
            log.warn("[BeancommCallback][verifySignature][签名头缺失][timestamp={}, appId={}, signaturePresent={}]",
                    timestamp, appId, StrUtil.isNotBlank(signature));
            throw new IllegalArgumentException("翼数通知签名头缺失");
        }
        if (!StrUtil.equals(appId, beancommOpenProperties.getAppId())) {
            log.warn("[BeancommCallback][verifySignature][AppId不匹配][requestAppId={}, configAppId={}]",
                    appId, beancommOpenProperties.getAppId());
            throw new IllegalArgumentException("翼数通知 AppId 不匹配");
        }

        long nowSecond = System.currentTimeMillis() / 1000L;
        long requestSecond;
        try {
            requestSecond = Long.parseLong(timestamp);
        } catch (Exception e) {
            throw new IllegalArgumentException("翼数通知 timestamp 格式错误");
        }

        int toleranceSeconds = beancommOpenProperties.getCallbackTimestampToleranceSeconds() == null
                ? 600
                : beancommOpenProperties.getCallbackTimestampToleranceSeconds();
        long diffSeconds = Math.abs(nowSecond - requestSecond);
        if (diffSeconds > toleranceSeconds) {
            log.warn("[BeancommCallback][verifySignature][timestamp超时][nowSecond={}, requestSecond={}, diffSeconds={}, toleranceSeconds={}]",
                    nowSecond, requestSecond, diffSeconds, toleranceSeconds);
            throw new IllegalArgumentException("翼数通知 timestamp 超过允许范围");
        }

        String expected = DigestUtil.md5Hex(rawBody + timestamp + beancommOpenProperties.getSecret());
        if (!StrUtil.equalsIgnoreCase(expected, signature)) {
            log.warn("[BeancommCallback][verifySignature][签名错误][expected={}, actual={}, timestamp={}, appId={}]",
                    expected, signature, timestamp, appId);
            throw new IllegalArgumentException("翼数通知签名错误");
        }

        log.info("[BeancommCallback][verifySignature][验签通过][timestamp={}, appId={}, diffSeconds={}]",
                timestamp, appId, diffSeconds);
    }

    /**
     * 处理透传通知。
     */
    private void handlePassthrough(BeancommDeviceNotifyDTO notifyDTO,
                                   String passthrough,
                                   String rawBody) {
        String hex = cleanHex(passthrough);
        Integer bytes = StrUtil.isBlank(hex) ? null : hex.length() / 2;

        log.info("[BeancommCallback][passthrough][收到透传通知][hotelId={}, roomUuid={}, roomNo={}, deviceName={}, type={}, mac={}, passthrough={}, cleanHex={}, bytes={}]",
                notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getRoomNo(), notifyDTO.getDeviceName(),
                notifyDTO.getType(), notifyDTO.getMac(), passthrough, hex, bytes);

        if (StrUtil.isBlank(hex)) {
            log.warn("[BeancommCallback][passthrough][空透传内容][hotelId={}, roomUuid={}, type={}, mac={}, rawBody={}]",
                    notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getType(), notifyDTO.getMac(), rawBody);
            return;
        }

        if ((hex.length() & 1) == 1) {
            log.warn("[BeancommCallback][passthrough][HEX长度不是偶数][hotelId={}, roomUuid={}, type={}, mac={}, rawHex={}, hexLength={}]",
                    notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getType(), notifyDTO.getMac(), hex, hex.length());
            return;
        }

        if (hex.startsWith("B4")) {
            parseB4AndLog(notifyDTO, hex);
            return;
        }

        if (hex.startsWith("B5")) {
            log.info("[BeancommCallback][B5][收到门锁物理操作记录][hotelId={}, roomUuid={}, roomNo={}, type={}, mac={}, rawHex={}, bytes={}]",
                    notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getRoomNo(), notifyDTO.getType(), notifyDTO.getMac(), hex, hex.length() / 2);
            return;
        }

        if (hex.startsWith("A4")) {
            log.warn("[BeancommCallback][A4][收到A4透传内容][注意：这更像下发回显，不是B4执行结果][hotelId={}, roomUuid={}, roomNo={}, type={}, mac={}, rawHex={}, bytes={}]",
                    notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getRoomNo(), notifyDTO.getType(), notifyDTO.getMac(), hex, hex.length() / 2);
            return;
        }

        log.info("[BeancommCallback][passthrough][未知透传内容][hotelId={}, roomUuid={}, roomNo={}, type={}, mac={}, rawHex={}, bytes={}]",
                notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getRoomNo(), notifyDTO.getType(), notifyDTO.getMac(), hex, hex.length() / 2);
    }

    /**
     * B4：门锁执行指令结果上传，11B。
     *
     * <p>B4 + messageId(3B) + result(1B) + battery(1B) + firmware(1B) + utc(4B)</p>
     */
    private void parseB4AndLog(BeancommDeviceNotifyDTO notifyDTO, String hex) {
        if (hex.length() != 22) {
            log.warn("[BeancommCallback][B4][长度异常][hotelId={}, roomUuid={}, roomNo={}, type={}, mac={}, rawHex={}, hexLength={}, bytes={}]",
                    notifyDTO.getHotelId(), notifyDTO.getRoomUuid(), notifyDTO.getRoomNo(), notifyDTO.getType(), notifyDTO.getMac(),
                    hex, hex.length(), hex.length() / 2);
            return;
        }

        String cmd = hex.substring(0, 2);
        String messageId = hex.substring(2, 8);
        String resultCode = hex.substring(8, 10);
        String batteryHex = hex.substring(10, 12);
        String firmwareVersion = hex.substring(12, 14);
        String eventUtcHex = hex.substring(14, 22);

        Integer battery = Integer.parseInt(batteryHex, 16);

        log.info("[BeancommCallback][B4][门锁执行指令结果上传][hotelId={}, roomUuid={}, roomNo={}, type={}, mac={}, cmd={}, messageId={}, resultCode={}, resultName={}, battery={}, firmwareVersion={}, eventUtcHex={}, rawHex={}]",
                notifyDTO.getHotelId(),
                notifyDTO.getRoomUuid(),
                notifyDTO.getRoomNo(),
                notifyDTO.getType(),
                notifyDTO.getMac(),
                cmd,
                messageId,
                resultCode,
                resolveB4ResultName(resultCode),
                battery,
                firmwareVersion,
                eventUtcHex,
                hex);
    }

    /**
     * 插卡取电状态通知。
     */
    private void handlePlugCardStatus(BeancommDeviceNotifyDTO notifyDTO,
                                      String rawBody) {
        Object plugCard = getChangeValue(notifyDTO.getChange(), CHANGE_PLUG_CARD);
        Object onOff = getChangeValue(notifyDTO.getChange(), CHANGE_ON_OFF);

        log.info("[BeancommCallback][plugCardStatus][收到插卡取电状态通知][hotelId={}, roomUuid={}, roomNo={}, type={}, mac={}, plugCard={}, onOff={}, change={}, rawBody={}]",
                notifyDTO.getHotelId(),
                notifyDTO.getRoomUuid(),
                notifyDTO.getRoomNo(),
                notifyDTO.getType(),
                notifyDTO.getMac(),
                JsonUtils.toJsonString(plugCard),
                JsonUtils.toJsonString(onOff),
                JsonUtils.toJsonString(notifyDTO.getChange()),
                rawBody);
    }

    /**
     * 普通状态通知。
     */
    private void handleNormalStatus(BeancommDeviceNotifyDTO notifyDTO,
                                    String rawBody) {
        log.info("[BeancommCallback][status][收到普通状态通知][hotelId={}, roomUuid={}, roomNo={}, deviceName={}, type={}, mac={}, change={}, rawBody={}]",
                notifyDTO.getHotelId(),
                notifyDTO.getRoomUuid(),
                notifyDTO.getRoomNo(),
                notifyDTO.getDeviceName(),
                notifyDTO.getType(),
                notifyDTO.getMac(),
                JsonUtils.toJsonString(notifyDTO.getChange()),
                rawBody);
    }

    private Object getChangeValue(Map<String, Object> change, String key) {
        if (change == null || key == null) {
            return null;
        }
        Object value = change.get(key);
        if (value != null) {
            return value;
        }
        for (Map.Entry<String, Object> entry : change.entrySet()) {
            if (key.equalsIgnoreCase(entry.getKey())) {
                return entry.getValue();
            }
        }
        return null;
    }

    private boolean hasChangeKey(Map<String, Object> change, String key) {
        if (change == null || key == null) {
            return false;
        }
        if (change.containsKey(key)) {
            return true;
        }
        for (String itemKey : change.keySet()) {
            if (key.equalsIgnoreCase(itemKey)) {
                return true;
            }
        }
        return false;
    }

    private String cleanHex(String hex) {
        if (hex == null) {
            return null;
        }
        return hex.trim()
                .replace(" ", "")
                .replace(":", "")
                .replace("-", "")
                .replace("0x", "")
                .replace("0X", "")
                .toUpperCase(Locale.ROOT);
    }

    private String resolveB4ResultName(String code) {
        if ("01".equalsIgnoreCase(code)) {
            return "执行成功";
        }
        if ("02".equalsIgnoreCase(code)) {
            return "删除一个凭证成功";
        }
        if ("03".equalsIgnoreCase(code)) {
            return "删除所有凭证成功";
        }
        if ("04".equalsIgnoreCase(code)) {
            return "操作凭证失败";
        }
        if ("05".equalsIgnoreCase(code)) {
            return "没有找到凭证";
        }
        if ("06".equalsIgnoreCase(code)) {
            return "指令操作码没有找到";
        }
        if ("E0".equalsIgnoreCase(code)) {
            return "未激活状态";
        }
        if ("E1".equalsIgnoreCase(code)) {
            return "指令格式失败";
        }
        if ("E2".equalsIgnoreCase(code)) {
            return "校验位失败";
        }
        if ("E3".equalsIgnoreCase(code)) {
            return "校验密码失败";
        }
        if ("E4".equalsIgnoreCase(code)) {
            return "已反锁-不可开锁失败";
        }
        if ("E5".equalsIgnoreCase(code)) {
            return "指令时间过期";
        }
        if ("E6".equalsIgnoreCase(code)) {
            return "普通开锁失败-基准ID过期";
        }
        if ("E7".equalsIgnoreCase(code)) {
            return "楼层开锁失败-通卡基准ID过期";
        }
        if ("E8".equalsIgnoreCase(code)) {
            return "楼栋开锁失败-通卡基准ID过期";
        }
        if ("E9".equalsIgnoreCase(code)) {
            return "楼栋标识错误";
        }
        if ("EA".equalsIgnoreCase(code)) {
            return "楼栋标识错误";
        }
        if ("EB".equalsIgnoreCase(code)) {
            return "套房外门标识错误";
        }
        if ("EC".equalsIgnoreCase(code)) {
            return "套房内门标识错误";
        }
        if ("ED".equalsIgnoreCase(code)) {
            return "凭证不存在";
        }
        if ("EE".equalsIgnoreCase(code)) {
            return "CPU卡读卡失败";
        }
        if ("EF".equalsIgnoreCase(code)) {
            return "未配置主机MAC";
        }
        if ("F0".equalsIgnoreCase(code)) {
            return "扇区密码错误";
        }
        if ("F1".equalsIgnoreCase(code)) {
            return "房号不匹配-营销制卡";
        }
        if ("F2".equalsIgnoreCase(code)) {
            return "房号对应MAC不匹配";
        }
        if ("F3".equalsIgnoreCase(code)) {
            return "营销基准ID过期";
        }
        if ("F4".equalsIgnoreCase(code)) {
            return "未到入住时间";
        }
        if ("F5".equalsIgnoreCase(code)) {
            return "多门卡开锁失败-基准ID过期";
        }
        if ("F6".equalsIgnoreCase(code)) {
            return "多门卡开锁失败-不在时间段内";
        }
        if ("F7".equalsIgnoreCase(code)) {
            return "临时卡开锁失败-基准ID过期";
        }
        return "未知结果码";
    }
}
