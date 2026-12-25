package com.game.buildingstory.service;

/** 마지막 갱신일에 가장 크게 움직인 종목과 그 까닭. */
public record StockMoverView(String stockKey, String name, String changeText, String direction, String reason) {
}
