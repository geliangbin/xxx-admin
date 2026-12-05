package com.nexloko.lkl.module.hotel.service.iot.status;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

/**
 * EMQX Rule Engine $events/client/connected、$events/client/disconnected 输出事件。
 *
 * <p>时间字段使用 Object 承接，是为了兼容 EMQX 规则输出中的数字毫秒、字符串数字、
 * ISO-8601 字符串等不同表现形式；真正入库前由 Service 统一转换为 LocalDateTime。</p>
 */
@Data
@JsonIgnoreProperties(ignoreUnknown = true)
public class EmqxClientStatusEvent {

    /** EMQX MQTT Client ID。 */
    @JsonAlias({"client_id", "clientId"})
    private String clientid;

    /** MQTT username。 */
    @JsonAlias({"user_name", "userName"})
    private String username;

    /** 客户端远端地址，一般格式为 ip:port。 */
    @JsonAlias({"peerhost", "peer_host"})
    private String peername;

    /** Broker 监听地址，一般格式为 ip:port。 */
    private String sockname;

    /** MQTT 协议名称。 */
    @JsonProperty("proto_name")
    private String protoName;

    /** MQTT 协议版本：3/4/5。 */
    @JsonProperty("proto_ver")
    private Integer protoVer;

    /** Keep Alive 秒数。 */
    private Integer keepalive;

    /** MQTT5 clean_start 或 MQTT3 clean_session。 */
    @JsonProperty("clean_start")
    @JsonAlias({"clean_session", "cleanSession", "cleanStart"})
    private Boolean cleanStart;

    /** MQTT5 会话过期时间，秒。 */
    @JsonProperty("expiry_interval")
    private Long expiryInterval;

    /** 本次连接建立时间。 */
    @JsonProperty("connected_at")
    @JsonAlias({"connectedAt"})
    private Object connectedAt;

    /** 本次连接断开时间。 */
    @JsonProperty("disconnected_at")
    @JsonAlias({"disconnectedAt"})
    private Object disconnectedAt;

    /** 事件产生时间。 */
    private Object timestamp;

    /** EMQX 节点名。 */
    private String node;

    /** 断开原因，例如 normal、tcp_closed、keepalive_timeout、takenover。 */
    private String reason;
}
