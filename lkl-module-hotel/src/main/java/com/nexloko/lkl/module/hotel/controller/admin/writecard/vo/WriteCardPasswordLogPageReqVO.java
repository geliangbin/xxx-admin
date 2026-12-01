package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import lombok.Data;
import com.nexloko.lkl.framework.common.pojo.PageParam;
import org.springframework.format.annotation.DateTimeFormat;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import java.time.LocalDateTime;

@Data
public class WriteCardPasswordLogPageReqVO extends PageParam {
    @Pattern(regexp = "(?i)[0-9a-f]{12}")
    private String cardNumber;

    @NotNull private Long storeId;
    @Pattern(regexp = "|STORE_CONFIG|STORE_CARD_CONFIG|READER_CONFIG|CARD_KEY_A|CARD_CONFIG_KEY_A|CARD_MANUAL_KEY_A|CARD_HISTORY_KEY_A|CARD_AUTO_KEY_A|CARD_VERIFY")
    private String source;
    private Long operatorId;
    @Size(max = 100) private String operatorName;
    @Pattern(regexp = "|SUCCESS|PENDING|FAILED|UNKNOWN|CANCELLED|SUCCESS_STALE_CONFIG")
    private String status;
    @Size(max = 2)
    @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime[] createTime;
}
