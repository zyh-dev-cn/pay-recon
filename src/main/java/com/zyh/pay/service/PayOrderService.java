package com.zyh.pay.service;

import com.zyh.pay.dto.CreatePayOrderRequest;
import com.zyh.pay.entity.PayOrder;
import com.zyh.pay.vo.PayResultVO;

public interface PayOrderService {

    PayOrder create(CreatePayOrderRequest request);

    PayOrder getByPayNo(String payNo);

    PayOrder close(String payNo);

    PayResultVO pay(String payNo);
}
