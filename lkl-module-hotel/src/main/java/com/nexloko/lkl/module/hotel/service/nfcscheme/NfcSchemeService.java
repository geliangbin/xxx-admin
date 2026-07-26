package com.nexloko.lkl.module.hotel.service.nfcscheme;

import com.nexloko.lkl.module.hotel.controller.admin.nfcscheme.vo.NfcSchemeGenerateReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.nfcscheme.vo.NfcSchemeGenerateRespVO;

public interface NfcSchemeService {

    NfcSchemeGenerateRespVO generate(NfcSchemeGenerateReqVO reqVO);
}
