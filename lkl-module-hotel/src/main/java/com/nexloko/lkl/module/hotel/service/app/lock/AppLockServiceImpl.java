package com.nexloko.lkl.module.hotel.service.app.lock;

import cn.hutool.core.codec.Base64;
import cn.hutool.core.util.StrUtil;
import cn.hutool.extra.qrcode.QrCodeUtil;
import cn.hutool.extra.qrcode.QrConfig;
import cn.hutool.json.JSONObject;
import com.nexloko.lkl.module.hotel.controller.app.lock.vo.LockCmdRespVO;
import com.nexloko.lkl.module.hotel.util.LockUtil2;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigInteger;
import java.util.concurrent.atomic.AtomicLong;

@Service
@Slf4j
public class AppLockServiceImpl implements AppLockService {

    private static final AtomicLong MESSAGE_ID_COUNTER = new AtomicLong(System.currentTimeMillis() % 1000000);

    private static final String CODE_A0 = "A0";
    private static final String CODE_A2 = "A2";
    private static final String CODE_A4 = "A4";
    private static final String CODE_PWD = "PWD";
    private static final String CODE_QRCODE = "QRCODE";

    private static final String A2_FUNCTION_MODE = "09";

    @Override
    public String getLockCommand(String code, String macValue, Long storeId, String storeCode, String phone, String content, String functionMode) throws Exception {
        log.info("【AppLockService】生成门锁指令: code={}, macValue={}, storeId={}, storeCode={}", code, macValue, storeId, storeCode);

        String command;
        String codeUpper = code.toUpperCase();

        switch (codeUpper) {
            case CODE_A0:
                command = buildA0Command(storeCode, macValue);
                break;
            case CODE_A2:
                command = buildA2Command(storeCode, macValue, content, functionMode);
                break;
            case CODE_A4:
                command = buildA4Command(storeCode, macValue);
                break;
            case CODE_PWD:
                command = generateOfflinePassword(storeCode, macValue);
                break;
            case CODE_QRCODE:
                command = buildQrcodeCommand(storeCode, macValue);
                break;
            default:
                throw new IllegalArgumentException("不支持的指令码: " + code);
        }

        log.info("【AppLockService】指令生成成功: code={}, command={}", codeUpper, command);
        return command;
    }

    @Override
    public void reportLockReply(Long storeId, String storeCode, String deviceMac, String phone, String content) {
        log.info("【AppLockService】上报门锁回包: storeId={}, deviceMac={}, content={}, phone={}", storeId, deviceMac, content, phone);
    }

    @Override
    public LockCmdRespVO getLockCommandWithPasswordAndQrcode(String code, String macValue, Long storeId, String storeCode, String phone, String content, String functionMode,
                                                             Boolean needPassword, Boolean needQrcode,
                                                             String building, String floor, String baseId, Integer validSeconds) throws Exception {
        log.info("【AppLockService】生成门锁指令(含密码/二维码): code={}, macValue={}, storeId={}, storeCode={}, needPassword={}, needQrcode={}",
                code, macValue, storeId, storeCode, needPassword, needQrcode);

        String codeUpper = code.toUpperCase();
        String command;
        String password = null;
        String qrcode = null;
        String qrcodeBase64 = null;
        String cmd1 = null;
        String cmd2 = null;

        if (CODE_A4.equals(codeUpper)) {
            command = buildA4CommandWithParams(storeCode, macValue, building, floor, baseId, validSeconds);

            if (Boolean.TRUE.equals(needPassword)) {
                password = generateOfflinePassword(storeCode, macValue);
            }

            if (Boolean.TRUE.equals(needQrcode)) {
                JSONObject qrcodeJson = buildQrcodeContent(storeCode, macValue, command, password);
                qrcode = qrcodeJson.toString();
                QrConfig config = new QrConfig(256, 256);
                byte[] qrcodeBytes = QrCodeUtil.generatePng(qrcode, config);
                qrcodeBase64 = "data:image/png;base64," + Base64.encode(qrcodeBytes);
            }

            if (command != null && command.length() == 40) {
                cmd1 = command.substring(0, 32);
                cmd2 = command.substring(32);
            }
        } else if (CODE_PWD.equals(codeUpper)) {
            password = generateOfflinePassword(storeCode, macValue);
            command = "pwd";
        } else if (CODE_QRCODE.equals(codeUpper)) {
            password = generateOfflinePassword(storeCode, macValue);
            String a4Command = buildA4CommandWithParams(storeCode, macValue, building, floor, baseId, validSeconds);
            JSONObject qrcodeJson = buildQrcodeContent(storeCode, macValue, a4Command, password);
            qrcode = qrcodeJson.toString();
            QrConfig config = new QrConfig(256, 256);
            byte[] qrcodeBytes = QrCodeUtil.generatePng(qrcode, config);
            qrcodeBase64 = "data:image/png;base64," + Base64.encode(qrcodeBytes);
            command = "qrcode";
        } else if (CODE_A0.equals(codeUpper)) {
            // A0 对时指令单独处理
            command = buildA0Command(storeCode, macValue);
            return LockCmdRespVO.builder()
                    .command(codeUpper)
                    .data(command)
                    .build();
        } else if (CODE_A2.equals(codeUpper)) {
            // A2 激活指令单独处理
            command = buildA2Command(storeCode, macValue, content, functionMode);
            return LockCmdRespVO.builder()
                    .command(codeUpper)
                    .data(command)
                    .build();
        } else {
            command = getLockCommand(code, macValue, storeId, storeCode, phone, content, functionMode);
        }

        log.info("【AppLockService】指令生成成功: code={}, command={}, password={}", codeUpper, command, password);

        return LockCmdRespVO.builder()
                .command(command)
                .password(password)
                .qrcode(qrcode)
                .qrcodeBase64(qrcodeBase64)
                .cmd1(cmd1)
                .cmd2(cmd2)
                .build();
    }

    @Override
    public String getLockCommandForWriteCard(String code, String macValue, Long storeId, String storeCode, String phone,
                                             String building, String floor, String baseId, Integer validSeconds) throws Exception {
        log.info("【AppLockService】生成写卡器门锁指令: code={}, macValue={}, storeId={}, storeCode={}", code, macValue, storeId, storeCode);

        String codeUpper = code.toUpperCase();
        if (!CODE_A4.equals(codeUpper)) {
            throw new IllegalArgumentException("写卡器指令只支持A4指令");
        }

        String command = buildA4CommandWithParams(storeCode, macValue, building, floor, baseId, validSeconds);
        log.info("【AppLockService】写卡器指令生成成功: command={}", command);
        return command;
    }

    private String buildA4CommandWithParams(String storeCode, String macValue, String building, String floor, String baseId, Integer validSeconds) throws Exception {
        String messageId = generateMessageId();
        String storeIdHex = normalizeStoreIdToHex(storeCode);
        String buildingHex = StrUtil.blankToDefault(building, "00");
        String floorHex = StrUtil.blankToDefault(floor, "0000");
        String baseIdHex = StrUtil.blankToDefault(baseId, "00000000");
        int validSec = validSeconds != null && validSeconds > 0 ? validSeconds : 10;

        return LockUtil2.buildA4OpenLockCommand(
                storeIdHex,
                macValue,
                messageId,
                baseIdHex,
                buildingHex,
                floorHex,
                validSec
        );
    }

    private String generateOfflinePassword(String storeCode, String macValue) throws Exception {
        String storeIdHex = normalizeStoreIdToHex(storeCode);
        return LockUtil2.offlineSecret(storeIdHex, macValue, "00");
    }

    private JSONObject buildQrcodeContent(String storeCode, String macValue, String command, String password) {
        JSONObject json = new JSONObject();
        json.put("storeCode", storeCode);
        json.put("mac", macValue);
        json.put("cmd", command);
        if (password != null) {
            json.put("pwd", password);
        }
        json.put("timestamp", System.currentTimeMillis());
        return json;
    }

    private String buildQrcodeCommand(String storeCode, String macValue) throws Exception {
        String storeIdHex = normalizeStoreIdToHex(storeCode);
        String password = LockUtil2.offlineSecret(storeIdHex, macValue, "00");
        String a4Command = buildA4CommandWithParams(storeCode, macValue, null, null, null, 10);
        JSONObject qrcodeJson = buildQrcodeContent(storeCode, macValue, a4Command, password);
        QrConfig config = new QrConfig(256, 256);
        byte[] qrcodeBytes = QrCodeUtil.generatePng(qrcodeJson.toString(), config);
        return "data:image/png;base64," + Base64.encode(qrcodeBytes);
    }

    private String buildA0Command(String storeCode, String macValue) throws Exception {
        String messageId = generateMessageId();
        String storeIdHex = normalizeStoreIdToHex(storeCode);
        return LockUtil2.cmdA0(CODE_A0, storeIdHex, macValue, messageId);
    }

    private String buildA2Command(String storeCode, String macValue, String content, String functionMode) throws Exception {
        String messageId = generateMessageId();
        String storeIdHex = normalizeStoreIdToHex(storeCode);
        String cmdContent = StrUtil.blankToDefault(content, storeCode);
        String mode = StrUtil.blankToDefault(functionMode, A2_FUNCTION_MODE);
        return LockUtil2.cmdA2("A2", storeIdHex, macValue, messageId, mode, cmdContent);
    }

    private String buildA4Command(String storeCode, String macValue) throws Exception {
        return buildA4CommandWithParams(storeCode, macValue, null, null, null, null);
    }

    private String generateMessageId() {
        long id = MESSAGE_ID_COUNTER.incrementAndGet() % 1000000;
        return String.format("%06d", id);
    }

    private String normalizeStoreIdToHex(String storeCode) {
        if (StrUtil.isBlank(storeCode)) {
            return "000000000000";
        }
        String cleanCode = storeCode.replaceAll("[^0-9A-Fa-f]", "");
        if (cleanCode.length() < 12) {
            cleanCode = String.format("%012d", new BigInteger(cleanCode.isEmpty() ? "0" : cleanCode, 16));
        } else if (cleanCode.length() > 12) {
            cleanCode = cleanCode.substring(cleanCode.length() - 12);
        }
        return cleanCode.toUpperCase();
    }
}