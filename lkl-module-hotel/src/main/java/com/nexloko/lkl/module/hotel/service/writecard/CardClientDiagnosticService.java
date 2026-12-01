package com.nexloko.lkl.module.hotel.service.writecard;

import com.nexloko.lkl.framework.common.exception.ErrorCode;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.CardClientDiagnosticReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.writecard.vo.CardClientDiagnosticRespVO;
import com.nexloko.lkl.module.hotel.service.sectorpassword.CardSectorPasswordService;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import javax.annotation.Resource;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/** Hardware is local to the browser. Only allowlisted facts are translated here; no caller text is echoed. */
@Service
public class CardClientDiagnosticService {
    @Resource private CardSectorPasswordService passwords;
    private static final Map<String, ErrorCode> REASONS;
    static {
        Map<String, ErrorCode> reasons = new LinkedHashMap<>();
        reasons.put("CARD_KEY_001", CLIENT_CARD_KEY_001);
        reasons.put("CARD_KEY_002", CLIENT_CARD_KEY_002);
        reasons.put("CARD_KEY_003", CLIENT_CARD_KEY_003);
        reasons.put("CARD_KEY_004", CLIENT_CARD_KEY_004);
        reasons.put("CARD_KEY_005", CLIENT_CARD_KEY_005);
        reasons.put("CARD_KEY_006", CLIENT_CARD_KEY_006);
        reasons.put("CARD_KEY_007", CLIENT_CARD_KEY_007);
        reasons.put("CARD_KEY_008", CLIENT_CARD_KEY_008);
        reasons.put("CARD_KEY_009", CLIENT_CARD_KEY_009);
        reasons.put("CARD_KEY_010", CLIENT_CARD_KEY_010);
        reasons.put("CARD_KEY_011", CLIENT_CARD_KEY_011);
        reasons.put("CARD_KEY_012", CLIENT_CARD_KEY_012);
        reasons.put("CARD_KEY_013", CLIENT_CARD_KEY_013);
        reasons.put("CARD_KEY_014", CLIENT_CARD_KEY_014);
        reasons.put("CARD_KEY_015", CLIENT_CARD_KEY_015);
        reasons.put("CARD_KEY_016", CLIENT_CARD_KEY_016);
        reasons.put("CARD_KEY_017", CLIENT_CARD_KEY_017);
        reasons.put("CARD_KEY_018", CLIENT_CARD_KEY_018);
        reasons.put("CARD_KEY_019", CLIENT_CARD_KEY_019);
        reasons.put("CARD_KEY_020", CLIENT_CARD_KEY_020);
        reasons.put("CARD_KEY_021", CLIENT_CARD_KEY_021);
        reasons.put("CARD_KEY_022", CLIENT_CARD_KEY_022);
        reasons.put("CARD_KEY_023", CLIENT_CARD_KEY_023);
        reasons.put("CARD_KEY_024", CLIENT_CARD_KEY_024);
        reasons.put("CARD_KEY_025", CLIENT_CARD_KEY_025);
        reasons.put("CARD_KEY_026", CLIENT_CARD_KEY_026);
        reasons.put("CARD_KEY_027", CLIENT_CARD_KEY_027);
        reasons.put("CARD_KEY_028", CLIENT_CARD_KEY_028);
        reasons.put("CARD_KEY_029", CLIENT_CARD_KEY_029);
        reasons.put("CARD_KEY_030", CLIENT_CARD_KEY_030);
        reasons.put("CARD_KEY_031", CLIENT_CARD_KEY_031);
        reasons.put("CARD_KEY_032", CLIENT_CARD_KEY_032);
        reasons.put("CARD_KEY_033", CLIENT_CARD_KEY_033);
        reasons.put("CARD_KEY_034", CLIENT_CARD_KEY_034);
        reasons.put("CARD_KEY_035", CLIENT_CARD_KEY_035);
        reasons.put("CARD_KEY_036", CLIENT_CARD_KEY_036);
        reasons.put("CARD_KEY_037", CLIENT_CARD_KEY_037);
        reasons.put("CARD_KEY_038", CLIENT_CARD_KEY_038);
        reasons.put("CARD_KEY_039", CLIENT_CARD_KEY_039);
        reasons.put("CARD_KEY_040", CLIENT_CARD_KEY_040);
        reasons.put("CARD_KEY_041", CLIENT_CARD_KEY_041);
        reasons.put("CARD_KEY_042", CLIENT_CARD_KEY_042);
        reasons.put("CARD_KEY_043", CLIENT_CARD_KEY_043);
        reasons.put("CARD_KEY_044", CLIENT_CARD_KEY_044);
        reasons.put("CARD_KEY_045", CLIENT_CARD_KEY_045);
        reasons.put("CARD_KEY_046", CLIENT_CARD_KEY_046);
        reasons.put("CARD_KEY_047", CLIENT_CARD_KEY_047);
        reasons.put("CARD_CONFIG_048", CLIENT_CARD_CONFIG_048);
        reasons.put("CARD_CONFIG_049", CLIENT_CARD_CONFIG_049);
        reasons.put("CARD_ANALYSIS_050", CLIENT_CARD_ANALYSIS_050);
        reasons.put("CARD_ANALYSIS_051", CLIENT_CARD_ANALYSIS_051);
        reasons.put("CARD_ANALYSIS_052", CLIENT_CARD_ANALYSIS_052);
        reasons.put("CARD_ANALYSIS_053", CLIENT_CARD_ANALYSIS_053);
        reasons.put("CARD_ANALYSIS_054", CLIENT_CARD_ANALYSIS_054);
        reasons.put("CARD_OPERATION_FAILED", CLIENT_CARD_OPERATION_FAILED);
        reasons.put("CARD_CHANGED", CLIENT_CARD_CHANGED);
        reasons.put("CARD_READ_INVALID", CLIENT_CARD_READ_INVALID);
        reasons.put("CARD_READER_TIMEOUT", CLIENT_CARD_READER_TIMEOUT);
        reasons.put("CARD_READER_UNAVAILABLE", CLIENT_CARD_READER_UNAVAILABLE);
        reasons.put("CARD_NO_CARD", CLIENT_CARD_NO_CARD);
        reasons.put("CARD_READ_KEY_REJECTED", CLIENT_CARD_READ_KEY_REJECTED);
        reasons.put("CARD_READER_CHANGED", CLIENT_CARD_READER_CHANGED);
        reasons.put("CARD_KEY_AUDIT_FAILED", CLIENT_CARD_KEY_AUDIT_FAILED);
        reasons.put("CARD_KEY_STALE", CLIENT_CARD_KEY_STALE);
        reasons.put("CARD_ANALYSIS_LOG_UNAVAILABLE", CLIENT_CARD_ANALYSIS_LOG_UNAVAILABLE);
        reasons.put("CARD_ANALYSIS_INVALID", CLIENT_CARD_ANALYSIS_INVALID);
        reasons.put("CARD_CONFIG_INVALID_PASSWORD", CLIENT_CARD_CONFIG_INVALID_PASSWORD);
        reasons.put("CARD_CONFIG_INVALID_UID", CLIENT_CARD_CONFIG_INVALID_UID);
        reasons.put("CARD_WRITE_CONTEXT_CHANGED", CLIENT_CARD_WRITE_CONTEXT_CHANGED);
        reasons.put("CARD_UID_INVALID", CLIENT_CARD_UID_INVALID);
        reasons.put("CARD_WRITE_LOG_SECTOR", CLIENT_CARD_WRITE_LOG_SECTOR);
        reasons.put("CARD_WRITE_INVALID_COMMAND", CLIENT_CARD_WRITE_INVALID_COMMAND);
        reasons.put("CARD_WRITE_NO_RECORD", CLIENT_CARD_WRITE_NO_RECORD);
        reasons.put("CARD_WRITE_UNKNOWN", CLIENT_CARD_WRITE_UNKNOWN);
        reasons.put("CARD_WRITE_FAILED", CLIENT_CARD_WRITE_FAILED);
        reasons.put("CARD_WRITE_SYNC_FAILED", CLIENT_CARD_WRITE_SYNC_FAILED);
        reasons.put("CARD_WRITE_FAILURE_SYNC_FAILED", CLIENT_CARD_WRITE_FAILURE_SYNC_FAILED);
        reasons.put("CARD_WRITE_EXPIRY_REQUIRED", CLIENT_CARD_WRITE_EXPIRY_REQUIRED);
        reasons.put("CARD_WRITE_EXPIRY_INVALID", CLIENT_CARD_WRITE_EXPIRY_INVALID);
        reasons.put("CARD_WRITE_FLOOR_REQUIRED", CLIENT_CARD_WRITE_FLOOR_REQUIRED);
        reasons.put("CARD_WRITE_BUILD_REQUIRED", CLIENT_CARD_WRITE_BUILD_REQUIRED);
        reasons.put("CARD_WRITE_FORM_INVALID", CLIENT_CARD_WRITE_FORM_INVALID);
        reasons.put("CARD_WRITE_FLOOR_LIMIT", CLIENT_CARD_WRITE_FLOOR_LIMIT);
        reasons.put("CARD_CONFIG_MISSING", CLIENT_CARD_CONFIG_MISSING);
        reasons.put("CARD_CONFIG_STORE_MISMATCH", CLIENT_CARD_CONFIG_STORE_MISMATCH);
        reasons.put("CARD_CONFIG_SECTOR_INVALID", CLIENT_CARD_CONFIG_SECTOR_INVALID);
        reasons.put("CARD_CONFIG_PASSWORD_INVALID", CLIENT_CARD_CONFIG_PASSWORD_INVALID);
        REASONS = Collections.unmodifiableMap(reasons);
    }

    public CardClientDiagnosticRespVO resolve(CardClientDiagnosticReqVO request) {
        if (SecurityFrameworkUtils.getLoginUserId() == null) throw new AccessDeniedException("请先登录后操作发卡器");
        if (request == null || request.getStoreId() != null && request.getStoreId() < 0) throw exception(CARD_DIAGNOSTIC_INVALID);
        if (request.getStoreId() != null && request.getStoreId() > 0) passwords.requireStoreAccess(request.getStoreId());
        ErrorCode error = REASONS.get(request.getReason());
        if (error == null) throw exception(CARD_DIAGNOSTIC_INVALID);
        Integer sector = request.getSector();
        if (sector != null && (sector < 1 || sector > 15)) throw exception(CARD_DIAGNOSTIC_INVALID);
        String message = error.getMsg();
        if (message.contains("{sector}")) {
            if (sector == null) throw exception(CARD_DIAGNOSTIC_INVALID);
            message = message.replace("{sector}", String.valueOf(sector));
        }
        CardClientDiagnosticRespVO result = new CardClientDiagnosticRespVO();
        result.setCode(error.getCode());
        result.setMessage(message);
        return result;
    }
}
