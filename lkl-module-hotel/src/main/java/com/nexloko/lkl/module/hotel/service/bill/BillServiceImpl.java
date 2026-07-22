package com.nexloko.lkl.module.hotel.service.bill;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.StrUtil;
import com.alibaba.fastjson.JSONObject;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.nexloko.lkl.framework.common.pojo.PageResult;
import com.nexloko.lkl.framework.security.core.util.SecurityFrameworkUtils;
import com.nexloko.lkl.module.hotel.controller.admin.bill.vo.BillPageReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.bill.vo.BillProcessReqVO;
import com.nexloko.lkl.module.hotel.controller.admin.bill.vo.BillRespVO;
import com.nexloko.lkl.module.hotel.controller.admin.bill.vo.BillSaveReqVO;
import com.nexloko.lkl.module.hotel.dal.dataobject.bill.BillDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.chatrecord.ChatRecordDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.message.MessageDO;
import com.nexloko.lkl.module.hotel.dal.dataobject.roomextension.RoomExtensionDO;
import com.nexloko.lkl.module.hotel.dal.mysql.bill.BillMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.chatrecord.ChatRecordMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.message.MessageMapper;
import com.nexloko.lkl.module.hotel.dal.mysql.roomextension.RoomExtensionMapper;
import com.nexloko.lkl.module.hotel.mq.producer.HotelChatRealtimePublisher;
import com.nexloko.lkl.module.system.dal.dataobject.mail.MailAccountDO;
import com.nexloko.lkl.module.system.service.mail.MailAccountService;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.InputStreamSource;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.validation.annotation.Validated;

import javax.annotation.Resource;
import javax.mail.internet.MimeMessage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.nexloko.lkl.framework.common.exception.util.ServiceExceptionUtil.exception;
import static com.nexloko.lkl.module.hotel.enums.ErrorCodeConstants.*;

/** 酒店发票管理 Service 实现。 */
@Service
@Validated
@Slf4j
public class BillServiceImpl implements BillService {

    private static final int STATUS_PENDING = 0;
    private static final int STATUS_ISSUED = 1;
    private static final int STATUS_REJECTED = 2;
    private static final int STATUS_CANCELLED = 3;
    private static final int EMAIL_NOT_SENT = 0;
    private static final int EMAIL_SENT = 1;
    private static final int EMAIL_FAILED = 2;
    private static final int INVOICE_WORK_ORDER_TYPE = 5;
    private static final int HTTP_TIMEOUT_MILLIS = 30_000;

    @Resource
    private BillMapper billMapper;
    @Resource
    private RoomExtensionMapper roomExtensionMapper;
    @Resource
    private ChatRecordMapper chatRecordMapper;
    @Resource
    private MessageMapper messageMapper;
    @Resource
    private MailAccountService mailAccountService;
    @Resource
    private HotelChatRealtimePublisher hotelChatRealtimePublisher;

    @Override
    public BillRespVO getBill(Long id, Long storeId) {
        BillRespVO result = billMapper.selectAdminDetail(id, storeId);
        if (result == null) {
            throw exception(BILL_NOT_EXISTS);
        }
        fillDisplayFields(Collections.singletonList(result));
        return result;
    }

    @Override
    public PageResult<BillRespVO> getBillPage(BillPageReqVO pageReqVO) {
        PageResult<BillRespVO> pageResult = billMapper.selectAdminPage(pageReqVO);
        fillDisplayFields(pageResult.getList());
        return pageResult;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createBill(BillSaveReqVO reqVO) {
        Integer targetStatus = normalizeStatus(reqVO.getStatus(), STATUS_PENDING);
        validateStatus(targetStatus);
        String billFile = trimToNull(reqVO.getBillFile());
        String rejectReason = trimToNull(reqVO.getRejectReason());
        String format = normalizeFormat(reqVO.getFormat());
        if (Objects.equals(targetStatus, STATUS_ISSUED)) {
            validateIssueFile(billFile, format);
        }
        if (Objects.equals(targetStatus, STATUS_REJECTED) && StrUtil.isBlank(rejectReason)) {
            throw exception(BILL_REJECT_REASON_REQUIRED);
        }

        LocalDateTime now = LocalDateTime.now();
        String operator = getCurrentOperator();
        BillDO bill = new BillDO();
        bill.setStoreId(reqVO.getStoreId());
        bill.setDeptId(reqVO.getDeptId());
        bill.setPhone(trimToNull(reqVO.getPhone()));
        bill.setType(trimToNull(reqVO.getType()));
        bill.setMail(trimToNull(reqVO.getMail()));
        bill.setFormat(format);
        bill.setCompanyId(reqVO.getCompanyId());
        bill.setRemark(trimToNull(reqVO.getRemark()));
        bill.setStatus(targetStatus);
        bill.setBillFile(billFile);
        bill.setEmailStatus(normalizeEmailStatus(reqVO.getEmailStatus()));
        bill.setRejectReason(rejectReason);
        bill.setCreateTime(now);
        bill.setUpdateTime(now);
        bill.setCreator(operator);
        bill.setUpdater(operator);
        bill.setDeleted(false);
        if (!Objects.equals(targetStatus, STATUS_PENDING)) {
            bill.setUpdateBy(operator);
            bill.setProcessedTime(now);
        }
        billMapper.insert(bill);
        return bill.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateBill(BillSaveReqVO reqVO) {
        if (reqVO.getId() == null) {
            throw exception(BILL_NOT_EXISTS);
        }
        BillDO current = lockBill(reqVO.getId(), reqVO.getStoreId());
        Integer targetStatus = normalizeStatus(reqVO.getStatus(), current.getStatus());
        validateStatus(targetStatus);

        String finalFormat = normalizeFormat(StrUtil.blankToDefault(reqVO.getFormat(), current.getFormat()));
        String finalBillFile = StrUtil.blankToDefault(trimToNull(reqVO.getBillFile()), current.getBillFile());
        String finalRejectReason = StrUtil.blankToDefault(trimToNull(reqVO.getRejectReason()), current.getRejectReason());
        if (Objects.equals(targetStatus, STATUS_ISSUED)) {
            validateIssueFile(finalBillFile, finalFormat);
        }
        if (Objects.equals(targetStatus, STATUS_REJECTED) && StrUtil.isBlank(finalRejectReason)) {
            throw exception(BILL_REJECT_REASON_REQUIRED);
        }

        if (Objects.equals(current.getStatus(), STATUS_PENDING)
                && (Objects.equals(targetStatus, STATUS_ISSUED) || Objects.equals(targetStatus, STATUS_REJECTED))) {
            updateEditableFields(reqVO, false, STATUS_PENDING, false);
            processBillInternal(reqVO.getId(), reqVO.getStoreId(), targetStatus, finalBillFile, finalRejectReason);
            return;
        }
        if (Objects.equals(current.getStatus(), STATUS_PENDING) && Objects.equals(targetStatus, STATUS_CANCELLED)) {
            updateEditableFields(reqVO, false, STATUS_PENDING, false);
            cancelBillInternal(reqVO.getId(), reqVO.getStoreId(), finalRejectReason);
            return;
        }
        if (!Objects.equals(targetStatus, current.getStatus())) {
            throw exception(BILL_ALREADY_PROCESSED);
        }
        updateEditableFields(reqVO, true, targetStatus, !Objects.equals(targetStatus, STATUS_PENDING));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteBill(Long id, Long storeId) {
        BillDO bill = lockBill(id, storeId);
        if (Objects.equals(bill.getStatus(), STATUS_PENDING)) {
            cancelBillInternal(id, storeId, "后台删除发票申请");
        }
        int deleted = billMapper.delete(Wrappers.lambdaQuery(BillDO.class)
                .eq(BillDO::getId, id)
                .eq(BillDO::getStoreId, storeId)
                .eq(BillDO::getDeleted, false));
        if (deleted <= 0) {
            throw exception(BILL_PROCESS_FAILED);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void processBill(BillProcessReqVO reqVO) {
        processBillInternal(reqVO.getId(), reqVO.getStoreId(), reqVO.getStatus(), reqVO.getBillFile(), reqVO.getRejectReason());
    }

    private void processBillInternal(Long id, Long storeId, Integer status, String billFile, String rejectReason) {
        if (!Objects.equals(status, STATUS_ISSUED) && !Objects.equals(status, STATUS_REJECTED)) {
            throw exception(BILL_STATUS_INVALID);
        }
        billFile = trimToNull(billFile);
        rejectReason = trimToNull(rejectReason);
        if (Objects.equals(status, STATUS_ISSUED) && StrUtil.isBlank(billFile)) {
            throw exception(BILL_FILE_REQUIRED);
        }
        if (Objects.equals(status, STATUS_REJECTED) && StrUtil.isBlank(rejectReason)) {
            throw exception(BILL_REJECT_REASON_REQUIRED);
        }

        BillDO bill = lockBill(id, storeId);
        if (!Objects.equals(bill.getStatus(), STATUS_PENDING)) {
            throw exception(BILL_ALREADY_PROCESSED);
        }
        if (Objects.equals(status, STATUS_ISSUED) && !isInvoiceFileCompatible(billFile, bill.getFormat())) {
            throw exception(BILL_FILE_FORMAT_INVALID);
        }

        RoomExtensionDO workOrder = lockInvoiceWorkOrder(bill.getId(), bill.getStoreId(), true);
        LocalDateTime now = LocalDateTime.now();
        String operator = getCurrentOperator();
        int billUpdated = billMapper.update(null, Wrappers.lambdaUpdate(BillDO.class)
                .set(BillDO::getStatus, status)
                .set(BillDO::getBillFile, Objects.equals(status, STATUS_ISSUED) ? billFile : null)
                .set(BillDO::getRejectReason, Objects.equals(status, STATUS_REJECTED) ? rejectReason : null)
                .set(BillDO::getEmailStatus, EMAIL_NOT_SENT)
                .set(BillDO::getUpdateBy, operator)
                .set(BillDO::getProcessedTime, now)
                .set(BillDO::getUpdater, operator)
                .set(BillDO::getUpdateTime, now)
                .eq(BillDO::getId, bill.getId())
                .eq(BillDO::getStoreId, bill.getStoreId())
                .eq(BillDO::getStatus, STATUS_PENDING)
                .eq(BillDO::getDeleted, false));
        if (billUpdated != 1) {
            throw exception(BILL_PROCESS_FAILED);
        }

        List<ChatRecordDO> relatedChats = listWorkOrderChats(bill.getStoreId(), workOrder.getId());

        int workOrderUpdated = roomExtensionMapper.update(null,
                Wrappers.lambdaUpdate(RoomExtensionDO.class)
                        .set(RoomExtensionDO::getStatus, status)
                        .set(RoomExtensionDO::getReason, Objects.equals(status, STATUS_REJECTED) ? rejectReason : null)
                        .set(RoomExtensionDO::getUpdateBy, operator)
                        .set(RoomExtensionDO::getUpdater, operator)
                        .set(RoomExtensionDO::getUpdateTime, now)
                        .eq(RoomExtensionDO::getId, workOrder.getId())
                        .eq(RoomExtensionDO::getStoreId, bill.getStoreId())
                        .eq(RoomExtensionDO::getBillId, bill.getId())
                        .eq(RoomExtensionDO::getStatus, STATUS_PENDING)
                        .eq(RoomExtensionDO::getDeleted, false));
        if (workOrderUpdated != 1) {
            throw exception(BILL_PROCESS_FAILED);
        }

        chatRecordMapper.update(null, Wrappers.lambdaUpdate(ChatRecordDO.class)
                .set(ChatRecordDO::getStatus, status)
                .set(ChatRecordDO::getUpdater, operator)
                .set(ChatRecordDO::getUpdateTime, now)
                .eq(ChatRecordDO::getStoreId, bill.getStoreId())
                .eq(ChatRecordDO::getRequestId, workOrder.getId())
                .eq(ChatRecordDO::getDeleted, false));

        MessageDO message = MessageDO.builder()
                .requestId(workOrder.getId())
                .storeId(bill.getStoreId())
                .orderId(workOrder.getOrderId())
                .phone(bill.getPhone())
                .type(INVOICE_WORK_ORDER_TYPE)
                .status(0)
                .targetRole("guest")
                .title(Objects.equals(status, STATUS_ISSUED) ? "电子发票已开具" : "开票申请已拒绝")
                .content(Objects.equals(status, STATUS_ISSUED)
                        ? "您的电子发票已开具，可在小程序开票记录中查看和下载。"
                        : "您的开票申请未通过，原因：" + rejectReason)
                .build();
        messageMapper.insert(message);
        publishWorkOrderStatusAfterCommit(relatedChats, workOrder.getId(), status);
    }

    private void cancelBillInternal(Long id, Long storeId, String reason) {
        BillDO bill = lockBill(id, storeId);
        if (!Objects.equals(bill.getStatus(), STATUS_PENDING)) {
            throw exception(BILL_ALREADY_PROCESSED);
        }
        LocalDateTime now = LocalDateTime.now();
        String operator = getCurrentOperator();
        int billUpdated = billMapper.update(null, Wrappers.lambdaUpdate(BillDO.class)
                .set(BillDO::getStatus, STATUS_CANCELLED)
                .set(BillDO::getRejectReason, trimToNull(reason))
                .set(BillDO::getEmailStatus, EMAIL_NOT_SENT)
                .set(BillDO::getUpdateBy, operator)
                .set(BillDO::getProcessedTime, now)
                .set(BillDO::getUpdater, operator)
                .set(BillDO::getUpdateTime, now)
                .eq(BillDO::getId, bill.getId())
                .eq(BillDO::getStoreId, bill.getStoreId())
                .eq(BillDO::getStatus, STATUS_PENDING)
                .eq(BillDO::getDeleted, false));
        if (billUpdated != 1) {
            throw exception(BILL_PROCESS_FAILED);
        }

        RoomExtensionDO workOrder = lockInvoiceWorkOrder(bill.getId(), bill.getStoreId(), false);
        if (workOrder != null) {
            List<ChatRecordDO> relatedChats = listWorkOrderChats(bill.getStoreId(), workOrder.getId());
            roomExtensionMapper.update(null, Wrappers.lambdaUpdate(RoomExtensionDO.class)
                    .set(RoomExtensionDO::getStatus, STATUS_CANCELLED)
                    .set(RoomExtensionDO::getReason, trimToNull(reason))
                    .set(RoomExtensionDO::getUpdateBy, operator)
                    .set(RoomExtensionDO::getUpdater, operator)
                    .set(RoomExtensionDO::getUpdateTime, now)
                    .eq(RoomExtensionDO::getId, workOrder.getId())
                    .eq(RoomExtensionDO::getStoreId, bill.getStoreId())
                    .eq(RoomExtensionDO::getBillId, bill.getId())
                    .eq(RoomExtensionDO::getStatus, STATUS_PENDING)
                    .eq(RoomExtensionDO::getDeleted, false));
            chatRecordMapper.update(null, Wrappers.lambdaUpdate(ChatRecordDO.class)
                    .set(ChatRecordDO::getStatus, STATUS_ISSUED)
                    .set(ChatRecordDO::getUpdater, operator)
                    .set(ChatRecordDO::getUpdateTime, now)
                    .eq(ChatRecordDO::getStoreId, bill.getStoreId())
                    .eq(ChatRecordDO::getRequestId, workOrder.getId())
                    .eq(ChatRecordDO::getDeleted, false));
            MessageDO message = MessageDO.builder()
                    .requestId(workOrder.getId())
                    .storeId(bill.getStoreId())
                    .orderId(workOrder.getOrderId())
                    .phone(bill.getPhone())
                    .type(INVOICE_WORK_ORDER_TYPE)
                    .status(0)
                    .targetRole("guest")
                    .title("开票申请已取消")
                    .content("您的开票申请已取消，如仍需发票，请重新提交申请。")
                    .build();
            messageMapper.insert(message);
            publishWorkOrderStatusAfterCommit(relatedChats, workOrder.getId(), STATUS_CANCELLED);
        }
    }

    @Override
    public void sendBillEmail(Long id, Long storeId) {
        BillRespVO bill = getBill(id, storeId);
        if (!Objects.equals(bill.getStatus(), STATUS_ISSUED) || StrUtil.isBlank(bill.getBillFile())) {
            throw exception(BILL_FILE_REQUIRED);
        }
        if (StrUtil.isBlank(bill.getMail())) {
            throw exception(BILL_MAIL_REQUIRED);
        }

        MailAccountDO mailAccount = resolveInvoiceMailAccount();
        JavaMailSenderImpl mailSender = buildInvoiceMailSender(mailAccount);

        try {
            MimeMessage mimeMessage = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, StandardCharsets.UTF_8.name());
            helper.setFrom(resolveMailFrom(mailAccount));
            helper.setTo(StrUtil.trim(bill.getMail()));
            helper.setSubject("电子发票已开具" + (StrUtil.isBlank(bill.getStoreName()) ? "" : " - " + bill.getStoreName()));
            helper.setText(buildEmailBody(bill), false);
            for (InvoiceAttachment attachment : buildInvoiceAttachments(bill)) {
                helper.addAttachment(attachment.getFileName(), attachment.getInputStreamSource());
            }
            mailSender.send(mimeMessage);
            updateEmailStatus(id, storeId, EMAIL_SENT);
        } catch (Exception ex) {
            log.error("发送发票邮件失败，billId={}, storeId={}, mail={}, smtpHost={}, smtpPort={}, sender={}",
                    id, storeId, bill.getMail(), mailAccount.getHost(), mailAccount.getPort(), resolveMailFrom(mailAccount), ex);
            updateEmailStatus(id, storeId, EMAIL_FAILED);
            throw exception(BILL_MAIL_SEND_FAILED);
        }
    }

    /**
     * 发票发送邮箱从后台“邮箱账号/邮箱配置”读取，不再依赖 application.yaml 的 spring.mail 配置。
     * 当前没有发票专属账号字段时，默认使用第一条完整的邮箱账号配置。
     */
    private MailAccountDO resolveInvoiceMailAccount() {
        List<MailAccountDO> accounts = mailAccountService.getMailAccountList();
        if (CollUtil.isEmpty(accounts)) {
            throw exception(BILL_MAIL_NOT_CONFIGURED);
        }
        return accounts.stream()
                .filter(Objects::nonNull)
                .filter(account -> StrUtil.isNotBlank(account.getHost()))
                .filter(account -> account.getPort() != null && account.getPort() > 0)
                .filter(account -> StrUtil.isNotBlank(resolveMailUsername(account)))
                .filter(account -> StrUtil.isNotBlank(account.getPassword()))
                .findFirst()
                .orElseThrow(() -> exception(BILL_MAIL_NOT_CONFIGURED));
    }

    /**
     * 根据数据库邮箱配置动态创建发送器。
     * QQ 邮箱常见规则：465 使用 SSL，587 使用 STARTTLS。
     * 这里按端口自动纠正常见错误，避免 587 + SSL 直连导致 Unsupported or unrecognized SSL message。
     */
    private JavaMailSenderImpl buildInvoiceMailSender(MailAccountDO account) {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(StrUtil.trim(account.getHost()));
        sender.setPort(account.getPort());
        sender.setUsername(resolveMailUsername(account));
        sender.setPassword(StrUtil.trim(account.getPassword()));
        sender.setProtocol("smtp");
        sender.setDefaultEncoding(StandardCharsets.UTF_8.name());

        boolean sslEnable = resolveSslEnable(account);
        boolean starttlsEnable = resolveStarttlsEnable(account, sslEnable);

        Properties properties = sender.getJavaMailProperties();
        properties.put("mail.transport.protocol", "smtp");
        properties.put("mail.smtp.auth", "true");
        properties.put("mail.smtp.connectiontimeout", String.valueOf(HTTP_TIMEOUT_MILLIS));
        properties.put("mail.smtp.timeout", String.valueOf(HTTP_TIMEOUT_MILLIS));
        properties.put("mail.smtp.writetimeout", String.valueOf(HTTP_TIMEOUT_MILLIS));
        properties.put("mail.smtp.ssl.enable", String.valueOf(sslEnable));
        properties.put("mail.smtp.ssl.required", String.valueOf(sslEnable));
        properties.put("mail.smtp.starttls.enable", String.valueOf(starttlsEnable));
        properties.put("mail.smtp.starttls.required", String.valueOf(starttlsEnable));
        if (sslEnable) {
            properties.put("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory");
            properties.put("mail.smtp.socketFactory.fallback", "false");
        }
        return sender;
    }

    private String resolveMailUsername(MailAccountDO account) {
        return StrUtil.blankToDefault(trimToNull(account.getUsername()), trimToNull(account.getMail()));
    }

    private String resolveMailFrom(MailAccountDO account) {
        return StrUtil.blankToDefault(trimToNull(account.getMail()), resolveMailUsername(account));
    }

    private boolean resolveSslEnable(MailAccountDO account) {
        if (Integer.valueOf(465).equals(account.getPort())) {
            return true;
        }
        if (Integer.valueOf(587).equals(account.getPort())) {
            return false;
        }
        return Boolean.TRUE.equals(account.getSslEnable());
    }

    private boolean resolveStarttlsEnable(MailAccountDO account, boolean sslEnable) {
        if (sslEnable) {
            return false;
        }
        if (Integer.valueOf(587).equals(account.getPort())) {
            return true;
        }
        return Boolean.TRUE.equals(account.getStarttlsEnable());
    }

    private void updateEditableFields(BillSaveReqVO reqVO, boolean includeStatus, Integer status, boolean touchProcessed) {
        LocalDateTime now = LocalDateTime.now();
        String operator = getCurrentOperator();
        com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper<BillDO> updateWrapper = Wrappers.lambdaUpdate(BillDO.class)
                .set(BillDO::getDeptId, reqVO.getDeptId())
                .set(BillDO::getPhone, trimToNull(reqVO.getPhone()))
                .set(BillDO::getType, trimToNull(reqVO.getType()))
                .set(BillDO::getMail, trimToNull(reqVO.getMail()))
                .set(BillDO::getFormat, normalizeFormat(reqVO.getFormat()))
                .set(BillDO::getCompanyId, reqVO.getCompanyId())
                .set(BillDO::getRemark, trimToNull(reqVO.getRemark()))
                .set(BillDO::getBillFile, trimToNull(reqVO.getBillFile()))
                .set(BillDO::getEmailStatus, normalizeEmailStatus(reqVO.getEmailStatus()))
                .set(BillDO::getRejectReason, trimToNull(reqVO.getRejectReason()))
                .set(BillDO::getUpdater, operator)
                .set(BillDO::getUpdateTime, now)
                .eq(BillDO::getId, reqVO.getId())
                .eq(BillDO::getStoreId, reqVO.getStoreId())
                .eq(BillDO::getDeleted, false);
        if (includeStatus) {
            updateWrapper.set(BillDO::getStatus, status);
        }
        if (touchProcessed) {
            updateWrapper.set(BillDO::getUpdateBy, operator)
                    .set(BillDO::getProcessedTime, now);
        }
        if (billMapper.update(null, updateWrapper) != 1) {
            throw exception(BILL_PROCESS_FAILED);
        }
    }

    private BillDO lockBill(Long id, Long storeId) {
        List<BillDO> lockedBills = billMapper.selectList(Wrappers.lambdaQuery(BillDO.class)
                .eq(BillDO::getId, id)
                .eq(storeId != null, BillDO::getStoreId, storeId)
                .eq(BillDO::getDeleted, false)
                .last("FOR UPDATE"));
        BillDO bill = lockedBills.isEmpty() ? null : lockedBills.get(0);
        if (bill == null) {
            throw exception(BILL_NOT_EXISTS);
        }
        return bill;
    }

    private List<ChatRecordDO> listWorkOrderChats(Long storeId, Long requestId) {
        return chatRecordMapper.selectList(Wrappers.lambdaQuery(ChatRecordDO.class)
                .eq(ChatRecordDO::getStoreId, storeId)
                .eq(ChatRecordDO::getRequestId, requestId)
                .eq(ChatRecordDO::getDeleted, false));
    }

    /**
     * 发票处理原来只更新数据库，没有广播状态事件，其他浏览器只能一直保留旧弹框。
     * 现在事务提交后向所有节点广播每条消息的最新状态。
     */
    private void publishWorkOrderStatusAfterCommit(List<ChatRecordDO> chats,
                                                   Long requestId,
                                                   Integer status) {
        if (CollUtil.isEmpty(chats)) {
            return;
        }

        Runnable publisher = () -> chats.forEach(chat -> {
            JSONObject event = new JSONObject();
            event.put("event", "MESSAGE_STATUS_CHANGED");
            event.put("eventType", "MESSAGE_STATUS_CHANGED");
            event.put("id", chat.getId());
            event.put("chatId", chat.getId());
            event.put("requestId", requestId);
            event.put("workOrderId", requestId);
            event.put("storeId", chat.getStoreId());
            event.put("hotelId", chat.getStoreId());
            event.put("orderId", chat.getOrderId());
            event.put("phone", chat.getPhone());
            event.put("status", status);
            event.put("occurredAt", LocalDateTime.now().toString());
            hotelChatRealtimePublisher.publishToHotel(chat.getStoreId(), event.toJSONString());
        });

        if (TransactionSynchronizationManager.isActualTransactionActive()
                && TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    publisher.run();
                }
            });
            return;
        }
        publisher.run();
    }

    private RoomExtensionDO lockInvoiceWorkOrder(Long billId, Long storeId, boolean required) {
        List<RoomExtensionDO> lockedWorkOrders = roomExtensionMapper.selectList(Wrappers.lambdaQuery(RoomExtensionDO.class)
                .eq(RoomExtensionDO::getBillId, billId)
                .eq(RoomExtensionDO::getStoreId, storeId)
                .eq(RoomExtensionDO::getType, INVOICE_WORK_ORDER_TYPE)
                .eq(RoomExtensionDO::getDeleted, false)
                .last("FOR UPDATE"));
        RoomExtensionDO workOrder = lockedWorkOrders.isEmpty() ? null : lockedWorkOrders.get(0);
        if (workOrder == null && required) {
            throw exception(BILL_WORK_ORDER_NOT_EXISTS);
        }
        return workOrder;
    }

    private void updateEmailStatus(Long id, Long storeId, int emailStatus) {
        billMapper.update(null, Wrappers.lambdaUpdate(BillDO.class)
                .set(BillDO::getEmailStatus, emailStatus)
                .set(BillDO::getUpdater, getCurrentOperator())
                .set(BillDO::getUpdateTime, LocalDateTime.now())
                .eq(BillDO::getId, id)
                .eq(BillDO::getStoreId, storeId)
                .eq(BillDO::getDeleted, false));
    }

    private List<InvoiceAttachment> buildInvoiceAttachments(BillRespVO bill) throws IOException {
        List<InvoiceAttachment> attachments = new ArrayList<>();
        String[] fileUrls = bill.getBillFile().split(",");
        int index = 1;
        for (String rawUrl : fileUrls) {
            String fileUrl = trimToNull(rawUrl);
            if (StrUtil.isBlank(fileUrl)) {
                continue;
            }
            String fileName = resolveAttachmentName(bill, fileUrl, index);
            if (fileUrl.startsWith("http://") || fileUrl.startsWith("https://")) {
                attachments.add(new InvoiceAttachment(fileName, new ByteArrayResource(downloadRemoteFile(fileUrl))));
            } else {
                File file = new File(fileUrl);
                if (!file.exists() || !file.isFile()) {
                    throw new IOException("发票文件不存在：" + fileUrl);
                }
                attachments.add(new InvoiceAttachment(fileName, new FileSystemResource(file)));
            }
            index++;
        }
        if (attachments.isEmpty()) {
            throw new IOException("发票文件地址为空");
        }
        return attachments;
    }

    private byte[] downloadRemoteFile(String fileUrl) throws IOException {
        HttpURLConnection connection = (HttpURLConnection) new URL(fileUrl).openConnection();
        connection.setConnectTimeout(HTTP_TIMEOUT_MILLIS);
        connection.setReadTimeout(HTTP_TIMEOUT_MILLIS);
        connection.setRequestProperty("User-Agent", "lkl-invoice-mailer");
        int statusCode = connection.getResponseCode();
        if (statusCode >= 400) {
            throw new IOException("下载发票文件失败，HTTP 状态码：" + statusCode);
        }
        try (InputStream inputStream = connection.getInputStream();
             ByteArrayOutputStream outputStream = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[8192];
            int len;
            while ((len = inputStream.read(buffer)) != -1) {
                outputStream.write(buffer, 0, len);
            }
            return outputStream.toByteArray();
        } finally {
            connection.disconnect();
        }
    }

    private void validateIssueFile(String fileUrl, String expectedFormat) {
        if (StrUtil.isBlank(fileUrl)) {
            throw exception(BILL_FILE_REQUIRED);
        }
        if (!isInvoiceFileCompatible(fileUrl, expectedFormat)) {
            throw exception(BILL_FILE_FORMAT_INVALID);
        }
    }

    private boolean isInvoiceFileCompatible(String fileUrl, String expectedFormat) {
        String extension = extractExtension(fileUrl);
        if (!Objects.equals(extension, "pdf")
                && !Objects.equals(extension, "ofd")
                && !Objects.equals(extension, "xml")) {
            return false;
        }
        String expected = normalizeFormat(expectedFormat);
        return StrUtil.isBlank(expected) || Objects.equals(expected.toLowerCase(Locale.ROOT), extension);
    }

    private String extractExtension(String fileUrl) {
        String firstUrl = StrUtil.trim(fileUrl);
        int commaIndex = firstUrl.indexOf(',');
        if (commaIndex >= 0) {
            firstUrl = firstUrl.substring(0, commaIndex);
        }
        int queryIndex = firstUrl.indexOf('?');
        if (queryIndex >= 0) {
            firstUrl = firstUrl.substring(0, queryIndex);
        }
        int fragmentIndex = firstUrl.indexOf('#');
        if (fragmentIndex >= 0) {
            firstUrl = firstUrl.substring(0, fragmentIndex);
        }
        int dotIndex = firstUrl.lastIndexOf('.');
        return dotIndex >= 0 ? firstUrl.substring(dotIndex + 1).toLowerCase(Locale.ROOT) : "";
    }

    private String resolveAttachmentName(BillRespVO bill, String fileUrl, int index) {
        String cleanUrl = fileUrl;
        int queryIndex = cleanUrl.indexOf('?');
        if (queryIndex >= 0) {
            cleanUrl = cleanUrl.substring(0, queryIndex);
        }
        int fragmentIndex = cleanUrl.indexOf('#');
        if (fragmentIndex >= 0) {
            cleanUrl = cleanUrl.substring(0, fragmentIndex);
        }
        int slashIndex = Math.max(cleanUrl.lastIndexOf('/'), cleanUrl.lastIndexOf('\\'));
        String fileName = slashIndex >= 0 ? cleanUrl.substring(slashIndex + 1) : cleanUrl;
        try {
            fileName = URLDecoder.decode(fileName, StandardCharsets.UTF_8.name());
        } catch (Exception ignored) {
            // 保留原文件名
        }
        if (StrUtil.isBlank(fileName) || !fileName.contains(".")) {
            String extension = extractExtension(fileUrl);
            if (StrUtil.isBlank(extension)) {
                String normalizedFormat = normalizeFormat(bill.getFormat());
                extension = StrUtil.isBlank(normalizedFormat) ? "pdf" : normalizedFormat.toLowerCase(Locale.ROOT);
            }
            fileName = "电子发票-" + bill.getId() + (index > 1 ? "-" + index : "") + "." + extension;
        }
        return fileName.replaceAll("[\\r\\n\\\\/:*?\"<>|]", "_");
    }

    private String buildEmailBody(BillRespVO bill) {
        StringBuilder body = new StringBuilder();
        body.append("您好，您的电子发票已经开具，发票文件已随邮件附件发送。\n\n");
        if (StrUtil.isNotBlank(bill.getStoreName())) {
            body.append("门店：").append(bill.getStoreName()).append('\n');
        }
        if (StrUtil.isNotBlank(bill.getRoomNickNum())) {
            body.append("房间：").append(bill.getRoomNickNum()).append('\n');
        }
        if (StrUtil.isNotBlank(bill.getCompanyName())) {
            body.append("发票抬头：").append(bill.getCompanyName()).append('\n');
        }
        if (StrUtil.isNotBlank(bill.getFormat())) {
            body.append("文件格式：").append(bill.getFormat()).append('\n');
        }
        body.append("下载地址：").append(bill.getBillFile()).append("\n\n");
        body.append("本邮件由酒店服务系统自动发送，请勿直接回复。");
        return body.toString();
    }

    private void fillDisplayFields(List<BillRespVO> list) {
        if (CollUtil.isEmpty(list)) {
            return;
        }
        list.forEach(item -> {
            item.setStatusName(getStatusName(item.getStatus()));
            item.setEmailStatusName(getEmailStatusName(item.getEmailStatus()));
        });

        List<Long> requestIds = list.stream().map(BillRespVO::getRequestId)
                .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (requestIds.isEmpty()) {
            return;
        }
        List<ChatRecordDO> chatRecords = chatRecordMapper.selectList(Wrappers.lambdaQuery(ChatRecordDO.class)
                .in(ChatRecordDO::getRequestId, requestIds)
                .eq(ChatRecordDO::getMessageType, 1)
                .eq(ChatRecordDO::getDeleted, false)
                .orderByDesc(ChatRecordDO::getCreateTime)
                .orderByDesc(ChatRecordDO::getId));
        Map<Long, ChatRecordDO> latestChatMap = chatRecords.stream()
                .filter(item -> item.getRequestId() != null)
                .collect(Collectors.toMap(ChatRecordDO::getRequestId, Function.identity(), (first, ignored) -> first));
        list.forEach(item -> {
            ChatRecordDO chat = latestChatMap.get(item.getRequestId());
            if (chat != null) {
                item.setChatId(chat.getId());
            }
        });
    }

    private String getStatusName(Integer status) {
        if (Objects.equals(status, STATUS_PENDING)) return "申请中";
        if (Objects.equals(status, STATUS_ISSUED)) return "已开发票";
        if (Objects.equals(status, STATUS_REJECTED)) return "已拒绝";
        if (Objects.equals(status, STATUS_CANCELLED)) return "已取消";
        return "未知";
    }

    private String getEmailStatusName(Integer status) {
        if (Objects.equals(status, EMAIL_SENT)) return "已发送";
        if (Objects.equals(status, EMAIL_FAILED)) return "发送失败";
        return "未发送";
    }

    private String getCurrentOperator() {
        return StrUtil.blankToDefault(SecurityFrameworkUtils.getLoginUsername(),
                StrUtil.blankToDefault(SecurityFrameworkUtils.getLoginUserDisplayName(), "system"));
    }

    private String trimToNull(String value) {
        String result = StrUtil.trim(value);
        return StrUtil.isBlank(result) ? null : result;
    }

    private String normalizeFormat(String value) {
        String format = trimToNull(value);
        return format == null ? null : format.toUpperCase(Locale.ROOT);
    }

    private Integer normalizeStatus(Integer status, Integer defaultStatus) {
        return status == null ? defaultStatus : status;
    }

    private Integer normalizeEmailStatus(Integer status) {
        if (Objects.equals(status, EMAIL_SENT) || Objects.equals(status, EMAIL_FAILED)) {
            return status;
        }
        return EMAIL_NOT_SENT;
    }

    private void validateStatus(Integer status) {
        if (!Objects.equals(status, STATUS_PENDING)
                && !Objects.equals(status, STATUS_ISSUED)
                && !Objects.equals(status, STATUS_REJECTED)
                && !Objects.equals(status, STATUS_CANCELLED)) {
            throw exception(BILL_STATUS_INVALID);
        }
    }

    @Data
    @AllArgsConstructor
    private static class InvoiceAttachment {
        private String fileName;
        private InputStreamSource inputStreamSource;
    }
}
