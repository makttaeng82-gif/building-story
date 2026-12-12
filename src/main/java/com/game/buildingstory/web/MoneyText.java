package com.game.buildingstory.web;

import java.math.BigInteger;
import java.util.Locale;

import org.springframework.stereotype.Component;

@Component("moneyText")
public class MoneyText {
    /*
     * 화면 표시용 금액 문자열 변환 유틸리티다.
     *
     * 내부 계산은 long 원 단위로 하지만, 화면에는 1억/1만 단위처럼 읽기 쉬운 한국식 단위를 쓴다.
     */
    public String format(long amount) {
        if (amount == 0) {
            return "0원";
        }
        if (amount < 0) {
            return "-" + format(Math.negateExact(amount));
        }

        long jo = amount / 1_000_000_000_000L;
        amount %= 1_000_000_000_000L;
        long eok = amount / 100_000_000L;
        amount %= 100_000_000L;
        long man = amount / 10_000L;

        StringBuilder builder = new StringBuilder();
        if (jo > 0) {
            builder.append(jo).append("조");
        }
        if (eok > 0) {
            builder.append(eok).append("억");
        }
        if (man > 0 && jo == 0) {
            builder.append(man).append("만");
        }
        if (builder.isEmpty()) {
            builder.append(amount);
        }
        return builder.append("원").toString();
    }

    public String formatKoreanExact(long amount) {
        BigInteger remaining = BigInteger.valueOf(amount);
        String sign = remaining.signum() < 0 ? "-" : "";
        remaining = remaining.abs();

        BigInteger[] scales = {
                BigInteger.valueOf(1_000_000_000_000L),
                BigInteger.valueOf(100_000_000L),
                BigInteger.valueOf(10_000L)
        };
        String[] units = {"조", "억", "만"};
        StringBuilder text = new StringBuilder(sign);
        for (int index = 0; index < scales.length; index++) {
            BigInteger[] group = remaining.divideAndRemainder(scales[index]);
            if (group[0].signum() > 0) {
                if (text.length() > sign.length()) {
                    text.append(' ');
                }
                text.append(String.format(Locale.ROOT, "%,d", group[0])).append(units[index]);
            }
            remaining = group[1];
        }

        if (remaining.signum() > 0 || text.length() == sign.length()) {
            if (text.length() > sign.length()) {
                text.append(' ');
            }
            text.append(String.format(Locale.ROOT, "%,d원", remaining));
        } else {
            text.append('원');
        }
        return text.toString();
    }
}
