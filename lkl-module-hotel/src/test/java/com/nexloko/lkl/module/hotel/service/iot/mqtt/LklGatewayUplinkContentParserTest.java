package com.nexloko.lkl.module.hotel.service.iot.mqtt;

import com.nexloko.lkl.framework.iot.core.util.LklHexUtils;

import java.util.List;
import java.util.Map;

/** F2/01 -> C3/01 全量F0配置解析回归测试。 */
public final class LklGatewayUplinkContentParserTest {

    private static int count;

    private static void check(boolean value, String message) {
        count++;
        if (!value) throw new AssertionError("case " + count + ": " + message);
    }

    @SuppressWarnings("unchecked")
    public static void main(String[] args) {
        String contentHex = "F001076E65786C6F6B6F"
                + "F002083132333435363738"
                + "F0040701CDC4D63D55E0"
                + "F0050701FFFFFFFFFFFF";

        LklGatewayUplinkContentParser.DecodedContent decoded = LklGatewayUplinkContentParser.parse(
                0xC3, 0x01, LklHexUtils.fromHex(contentHex));
        Map<String, Object> fields = decoded.getFields();
        check(Integer.valueOf(4).equals(fields.get("configurationCount")), "应解析4条F0配置");
        check(contentHex.equals(fields.get("contentHex")), "C3/01包含F0/02时仍应保留完整contentHex供调试台展示");

        List<Map<String, Object>> configs = (List<Map<String, Object>>) fields.get("configurations");
        check("nexloko".equals(configs.get(0).get("wifiName")), "F0/01 WIFI名称");
        check("12345678".equals(configs.get(1).get("wifiPassword")), "F0/02 WIFI密码");
        check("CDC4D63D55E0".equals(configs.get(2).get("childMac")), "F0/04 门锁MAC");
        check(Integer.valueOf(1).equals(configs.get(2).get("slotIndex")), "F0/04 槽位");
        check("FFFFFFFFFFFF".equals(configs.get(3).get("deviceMac")), "F0/05 搜索设备MAC");
        check("配置搜索从机广播".equals(configs.get(3).get("configName")), "F0/05 配置名称");
        check("F001076E65786C6F6B6F".equals(configs.get(0).get("recordHex")), "F0/01 应保留完整协议记录HEX");
        check("F002083132333435363738".equals(configs.get(1).get("recordHex")), "F0/02 应保留完整协议记录HEX");
        check("F0040701CDC4D63D55E0".equals(configs.get(2).get("recordHex")), "F0/04 应保留完整协议记录HEX");
        check(Integer.valueOf(10).equals(configs.get(2).get("recordLength")), "F0/04 完整记录长度=3B头+7B值");

        LklGatewayUplinkContentParser.DecodedContent keyDecoded = LklGatewayUplinkContentParser.parse(
                0xC3, 0x01, LklHexUtils.fromHex("F00906112233445566"));
        Map<String, Object> keyFields = keyDecoded.getFields();
        check(!keyFields.containsKey("contentHex"), "F0/09 A密钥链不得暴露外层contentHex");
        List<Map<String, Object>> keyConfigs = (List<Map<String, Object>>) keyFields.get("configurations");
        check(!keyConfigs.get(0).containsKey("valueHex"), "F0/09 A密钥不得暴露valueHex");
        check(!keyConfigs.get(0).containsKey("recordHex"), "F0/09 A密钥不得暴露recordHex");
        check("读卡A密钥已隐藏".equals(keyConfigs.get(0).get("decodedValue")), "F0/09 应输出脱敏语义");

        System.out.println("PASS " + count + " F2/01 -> C3/01 F0 parser checks");
    }
}
