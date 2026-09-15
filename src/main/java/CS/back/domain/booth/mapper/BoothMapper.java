package CS.back.domain.booth.mapper;

import CS.back.domain.booth.dto.BoothResponseDto;
import CS.back.domain.booth.dto.LinkDto;
import CS.back.domain.booth.entity.Booth;
import CS.back.domain.booth.dto.CreateRequestDto;
import CS.back.domain.booth.entity.BoothLink;
import CS.back.domain.event.dto.EventSummaryDto;
import CS.back.domain.member.entity.Member;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.experimental.UtilityClass;

@UtilityClass

public class BoothMapper {

    private static String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    public static Booth toEntity(Member member, CreateRequestDto requestDto, String eventImageUrl) {
        Booth booth = new Booth();
        booth.setName(requestDto.getName());
        booth.setTitle(requestDto.getTitle());
        booth.setTeamNumber(trimToNull(requestDto.getTeamNumber()));
        booth.setDescription(requestDto.getDescription());
        booth.setOwner(member);
        booth.setTitleImage(eventImageUrl);

        if (requestDto.getLinks() != null) {
            int order = 0;
            for (LinkDto dto : requestDto.getLinks()) {
                BoothLink link = new BoothLink();
                link.setBooth(booth);
                link.setLabel(dto.getLabel());
                link.setUrl(dto.getUrl());
                link.setSortOrder(order++);
                booth.getLinks().add(link);
            }
        }
        return booth;
    }

    public static BoothResponseDto toResponseDto(Booth booth) {

        Set<EventSummaryDto> eventSummaries = booth.getEvents().stream()
                .map(event -> EventSummaryDto.builder()
                        .id(event.getId())
                        .title(event.getTitle())
                        .build())
                .collect(Collectors.toSet());

        List<LinkDto> links = booth.getLinks().stream()
                .map(l -> new LinkDto(l.getLabel(), l.getUrl()))
                .toList();
        List<String> imageUrls = new ArrayList<>(booth.getImageUrls());

        Member owner = booth.getOwner();
        return BoothResponseDto.builder()
                .id(booth.getId())
                .ownerId(owner != null ? owner.getId() : null)
                .ownerName(owner != null ? owner.getName() : null)
                .ownerProfileImageUrl(owner != null ? owner.getProfileImageUrl() : null)
                .name(booth.getName())
                .teamNumber(booth.getTeamNumber())
                .title(booth.getTitle())
                .description(booth.getDescription())
                .viewCount(booth.getViewCount())
                .cooldownViewCount(booth.getCooldownViewCount() != null ? booth.getCooldownViewCount() : 0L)
                .cooldownViewCountBackfilled(booth.getCooldownViewCountBackfilled())
                .likesCount(booth.getLikesCount())
                .visitorsCount(booth.getVisitorsCount())
                .commentsCount(booth.getCommentsCount())
                .titleImage(booth.getTitleImage())
                .imageUrls(imageUrls)
                .category(booth.getCategory())
                .awardTeam(booth.getAwardTeam())
                .links(links)
                .events(eventSummaries)
                .claimStatus(booth.getClaimStatus())
                .createdAt(booth.getCreatedAt())
                .updatedAt(booth.getUpdatedAt())
                .build();
    }

}
