package local.claims.desk;

import java.util.*;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

interface ClaimStore extends JpaRepository<Claim,UUID> {
    List<Claim> findByClaimantOrderByCreatedAtDesc(String claimant);
    List<Claim> findAllByOrderByCreatedAtAsc();
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Claim c where c.id = :id")
    Optional<Claim> forUpdate(@Param("id") UUID id);
}

interface Entries extends JpaRepository<ClaimEntry,UUID> {
    List<ClaimEntry> findByClaimIdOrderByPositionAsc(UUID claimId);
}
