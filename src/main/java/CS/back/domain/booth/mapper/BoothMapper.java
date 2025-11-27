package CS.back.domain.booth.mapper;

import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.dto.CreateRequestDto;
import lombok.experimental.UtilityClass;

@UtilityClass

public class BoothMapper {

    public static Booth toEntity(CreateRequestDto requestDto, String eventImageUrl) {
        Booth booth = new Booth();
        booth.setName(requestDto.getName());
        booth.setTitle(requestDto.getTitle());
        booth.setDescription(requestDto.getDescription());
        booth.setTitleImage(eventImageUrl);
        return booth;
    }

    public static BoothResponseDto toResponseDto(Booth booth) {
        return BoothResponseDto.builder()
                .id(booth.getId())
                .name(booth.getName())
                .title(booth.getTitle())
                .description(booth.getDescription())
                .viewCount(booth.getViewCount())
                .likesCount(booth.getLikesCount())
                .visitorsCount(booth.getVisitorsCount())
                .commentsCount(booth.getCommentsCount())
                .titleImage(booth.getTitleImage())
                .category(booth.getCategory())
                .build();
    }
}
