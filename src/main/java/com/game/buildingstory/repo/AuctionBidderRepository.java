package com.game.buildingstory.repo;

import com.game.buildingstory.domain.AuctionBidder;
import com.game.buildingstory.domain.AuctionEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** 대화형 경매의 경쟁자 목록을 경매 단위로 조회한다. */
public interface AuctionBidderRepository extends JpaRepository<AuctionBidder, Long> {
    List<AuctionBidder> findByAuctionOrderById(AuctionEvent auction);
}
