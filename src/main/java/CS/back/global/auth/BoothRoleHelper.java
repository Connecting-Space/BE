package CS.back.global.auth;

import CS.back.domain.booth.service.BoothService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component("boothRoleAuth")
@RequiredArgsConstructor
public class BoothRoleHelper {

    private final BoothService boothService;

    public boolean isBoothOwner(Long memberId, Long boothId) {
        return boothService.isBoothOwner(memberId, boothId);
    }

}
