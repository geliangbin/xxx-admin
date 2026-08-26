package com.nexloko.lkl.module.hotel.dal.dataobject.bluetoothtestlog;

import lombok.*;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.LocalDateTime;

@Document(collection = "bluetooth_test_log")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BluetoothTestLogDO {

    @Id
    private String id;

    @Indexed
    private Long storeId;

    private String storeCode;

    private String storeName;

    @Indexed
    private String deviceMac;

    private String testItem;

    private String testResult;

    private LocalDateTime testTime;

    private String operatorNickname;

    private String operatorPhone;

    private LocalDateTime createTime;
}