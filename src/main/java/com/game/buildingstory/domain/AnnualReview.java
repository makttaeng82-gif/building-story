package com.game.buildingstory.domain;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

/** 발행 당시 두 장의 문구와 수치를 보존한다. */
@Entity
@Table(name = "annual_review", uniqueConstraints = @UniqueConstraint(columnNames = {"player_id", "report_year"}))
public class AnnualReview {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "player_id")
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Player player;

    @Column(name = "report_year", nullable = false)
    private int year;

    @Column(length = 1)
    private String companyGrade;

    @Lob @Column(nullable = false)
    private String pages;

    protected AnnualReview() {}

    public AnnualReview(Player player, int year, String companyGrade, String pages) {
        this.player = player;
        this.year = year;
        this.companyGrade = companyGrade;
        this.pages = pages;
    }

    public String getPages() { return pages; }
}
