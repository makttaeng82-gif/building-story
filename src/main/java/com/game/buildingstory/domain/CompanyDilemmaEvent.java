package com.game.buildingstory.domain;

import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

/**
 * 대표이사(플레이어)가 직접 선택지를 결재하는 경영 딜레마 이벤트.
 * 월 결산 주기로 최대 1건 활성화되며, 기한 경과 시 자동 만료된다.
 */
@Entity
@Table(name = "company_dilemma_event", uniqueConstraints =
        @UniqueConstraint(name = "uk_company_dilemma_event", columnNames = {"company_id", "event_key"}))
public class CompanyDilemmaEvent {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private PlayerCompany company;

    private String eventKey;
    private String dilemmaKey;
    private int occurredMarketMonth;
    private int expiresMarketMonth;
    private boolean resolved;
    private String chosenOptionKey;
    private String resultSummary;

    protected CompanyDilemmaEvent() {
    }

    public CompanyDilemmaEvent(
            PlayerCompany company,
            String eventKey,
            String dilemmaKey,
            int occurredMarketMonth,
            int expiresMarketMonth
    ) {
        this.company = company;
        this.eventKey = eventKey;
        this.dilemmaKey = dilemmaKey;
        this.occurredMarketMonth = occurredMarketMonth;
        this.expiresMarketMonth = expiresMarketMonth;
        this.resolved = false;
    }

    public Long getId() { return id; }
    public PlayerCompany getCompany() { return company; }
    public String getEventKey() { return eventKey; }
    public String getDilemmaKey() { return dilemmaKey; }
    public int getOccurredMarketMonth() { return occurredMarketMonth; }
    public int getExpiresMarketMonth() { return expiresMarketMonth; }
    public boolean isResolved() { return resolved; }
    public String getChosenOptionKey() { return chosenOptionKey; }
    public String getResultSummary() { return resultSummary; }

    public void resolve(String optionKey, String summary) {
        this.resolved = true;
        this.chosenOptionKey = optionKey;
        this.resultSummary = summary;
    }

    public void expire() {
        this.resolved = true;
        this.chosenOptionKey = "EXPIRED";
        this.resultSummary = "결재 기한 경과로 보류 처리";
    }
}
