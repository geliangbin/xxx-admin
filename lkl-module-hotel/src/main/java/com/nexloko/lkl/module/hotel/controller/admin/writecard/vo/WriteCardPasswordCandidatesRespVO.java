package com.nexloko.lkl.module.hotel.controller.admin.writecard.vo;

import lombok.Data;
import java.util.List;

/** Only known keys are returned. The reader must authenticate the card to identify its current KeyA. */
@Data
public class WriteCardPasswordCandidatesRespVO {
    private Long storeId;
    private Integer cardSector;
    private String cardSectorPwd;
    private List<String> candidates;
}
