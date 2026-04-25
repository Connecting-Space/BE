package CS.back.domain.event.dto;

import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.map.dto.MapLayoutDto;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;

/** 부스 칸 연결 직후 배치도를 바로 갱신할 수 있도록 갱신된 맵을 함께 반환합니다. */
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class LinkBoothToSlotResponseDto {
    private BoothResponseDto booth;
    /** 이벤트에 배치도가 없으면 null */
    private MapLayoutDto mapLayout;
}
