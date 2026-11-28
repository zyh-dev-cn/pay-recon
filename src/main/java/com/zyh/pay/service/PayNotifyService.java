package com.zyh.pay.service;

import com.zyh.pay.dto.PayNotifyRequest;

public interface PayNotifyService {

    void handle(PayNotifyRequest request, String rawBody);
}
