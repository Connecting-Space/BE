package CS.back.domain.booth.util;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class BoothListDescriptionUtilTest {

    @Test
    void buildSearchText_includesAllFieldsAndFullDescription() {
        String description = "<p>지도교수: 김교수</p><p>학생: 홍길동, 김철수</p>";
        String searchText = BoothListDescriptionUtil.buildSearchText(
                "팀 알파",
                "스마트 부스",
                "A-12",
                description);

        assertThat(searchText).contains("팀 알파");
        assertThat(searchText).contains("스마트 부스");
        assertThat(searchText).contains("A-12");
        assertThat(searchText).contains("지도교수: 김교수");
        assertThat(searchText).contains("홍길동");
    }

    @Test
    void excerptForList_truncatesLongDescription() {
        String raw = "a".repeat(400);
        assertThat(BoothListDescriptionUtil.excerptForList(raw)).hasSize(281).endsWith("…");
    }
}
