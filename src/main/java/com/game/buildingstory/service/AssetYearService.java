package com.game.buildingstory.service;

import com.game.buildingstory.domain.Player;
import org.springframework.stereotype.Service;

import java.util.List;

/** 끝난 한 해의 개인 자산 기록을 결산에 넘긴다. */
@Service
public class AssetYearService {

    /** 1월 1일 정산 기록까지 남긴 뒤에 부른다. */
    public AssetYearSummary completedYear(Player player, int year) {
        return new AssetYearSummary(year, 0, 0, 0L, 0L, 0L, 0L, 0L, null, List.of());
    }
}
