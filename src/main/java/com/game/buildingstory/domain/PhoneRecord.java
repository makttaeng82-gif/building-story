package com.game.buildingstory.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Lob;

import java.math.BigDecimal;

/** 종류마다 현재 1위 한 건만 유지한다. 날짜가 없는 옛 발자취는 day=0. */
@Embeddable
public class PhoneRecord {
    @Column(nullable = false, precision = 38, scale = 15)
    private BigDecimal score;
    @Column(precision = 38, scale = 15)
    private BigDecimal previousScore;
    private int recordedDay;
    private String detailText;
    private String dateText;
    private boolean unread;
    private long revision;
    @Lob
    private String articleJson;

    protected PhoneRecord() {}

    public PhoneRecord(BigDecimal score, int day, String detail, String date, String articleJson) {
        this.score = score;
        this.recordedDay = day;
        this.detailText = detail;
        this.dateText = date;
        this.articleJson = articleJson;
    }

    void stamp(long revision, boolean unread, PhoneRecord last) {
        this.revision = revision;
        this.unread = unread;
        if (last != null) this.previousScore = last.score;
    }

    public BigDecimal score() { return score; }
    public BigDecimal previous() { return previousScore; }
    public String detail() { return detailText; }
    public int day() { return recordedDay; }
    public String date() { return dateText; }
    public String article() { return articleJson; }
    public boolean unread() { return unread; }
    public long revision() { return revision; }
    void markRead() { unread = false; }
}
