package CS.back.domain.member.repository;

import CS.back.domain.member.entity.Member;
import CS.back.domain.member.entity.OAuthProvider;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface MemberRepository extends JpaRepository<Member, Long> {
    Optional<Member> findByEmail(String email);

    Optional<Member> findByOauthProviderAndOauthProviderId(OAuthProvider oauthProvider, String oauthProviderId);

    boolean existsBySignupDedupKey(String signupDedupKey);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("delete from Member m where m.id = :id")
    void hardDeleteById(@Param("id") Long id);
}
