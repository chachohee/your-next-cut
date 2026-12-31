package com.yournextcut.purchase.dto;

/** 회차 열기 결과 (api.md 3.22). price: 쓴 포인트, balance: 남은 포인트 */
public record PurchaseResponse(Long episodeId, int price, int balance) {
}
