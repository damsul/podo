package com.podo.domain.payroom.exception;

import com.podo.global.exception.BusinessException;
import com.podo.global.exception.ErrorCode;

public class DuplicatePaymentRequestException extends BusinessException {

    public DuplicatePaymentRequestException() {
        super(ErrorCode.DUPLICATE_PAYMENT_REQUEST);
    }
}
