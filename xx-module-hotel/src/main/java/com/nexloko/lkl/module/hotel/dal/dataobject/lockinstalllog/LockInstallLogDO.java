package com.nexloko.lkl.module.hotel.dal.dataobject.lockinstalllog;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import java.time.LocalDateTime;

@Document(collection = "lock_install_log")
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LockInstallLogDO {

    @Id
    private String id;

    private Long storeId;

    private String storeCode;

    private String storeName;

    private String deviceMac;

    private String roomNickNum; 

    private String testItemsJson;

    private String operatorNickname;

    private String operatorPhone;

    private LocalDateTime createTime;
}