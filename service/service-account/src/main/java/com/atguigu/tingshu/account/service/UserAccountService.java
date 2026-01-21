package com.atguigu.tingshu.account.service;

import com.atguigu.tingshu.model.account.UserAccount;
import com.atguigu.tingshu.model.account.UserAccountDetail;
import com.atguigu.tingshu.vo.account.AccountDeductVo;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.IService;

import java.math.BigDecimal;

public interface UserAccountService extends IService<UserAccount> {

    /**
     * 初始化用户账户记录
     * @param userId 用户ID
     */
    void saveUserAccount(Long userId);

    /**
     * 获取当前登录用户账户可用余额
     *
     * @param userId 用户ID
     * @return
     */
    BigDecimal getAvailableAmount(Long userId);

    /**
     * 检查及扣减账户余额；增加账户变动日志
     * @param accountDeductVo
     */
    void checkAndDeduct(AccountDeductVo accountDeductVo);

    /**
     * 用户充值，支付成功后，充值业务处理
     * @param orderNo
     * @return
     */
    void rechargePaySuccess(String orderNo);

    /**
     * 分页查询当前用户充值、消费记录
     *
     * @param pageInfo 分页对象
     * @param tradeType 交易类型：1201-充值 1204-消费
     * @return
     */
    void getUserAccountDetailPage(Page<UserAccountDetail> pageInfo, String tradeType);
}
