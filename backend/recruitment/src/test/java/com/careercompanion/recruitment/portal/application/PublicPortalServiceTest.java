package com.careercompanion.recruitment.portal.application;

import com.careercompanion.recruitment.portal.persistence.PublicPortalMapper;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PublicPortalServiceTest {
    private final PublicPortalMapper mapper = mock(PublicPortalMapper.class);
    private final PublicPortalService service = new PublicPortalService(mapper);

    @Test
    void normalizesCompanyQueryAndReturnsPage() {
        var company = new PublicPortalViews.CompanySummary(
                21, "演示科技", null, "软件", "杭州",
                100, "介绍", 2, 3);
        when(mapper.countCompanies("智能", null, "杭州")).thenReturn(1L);
        when(mapper.companies("智能", null, "杭州", 10, 0))
                .thenReturn(List.of(company));

        var result = service.companies("1", "10", " 智能 ", null, " 杭州 ");

        assertThat(result.items()).containsExactly(company);
        assertThat(result.page()).isEqualTo(1);
        assertThat(result.total()).isEqualTo(1);
        verify(mapper).countCompanies("智能", null, "杭州");
    }

    @Test
    void rejectsInvalidPagingAndHidesMissingCompany() {
        assertThatThrownBy(() -> service.companies("0", "20", null, null, null))
                .isInstanceOf(PublicPortalException.class)
                .extracting("code")
                .isEqualTo("PUBLIC_PORTAL_VALIDATION_FAILED");

        when(mapper.company(999)).thenReturn(null);
        assertThatThrownBy(() -> service.company(999))
                .isInstanceOf(PublicPortalException.class)
                .extracting("code")
                .isEqualTo("PUBLIC_COMPANY_NOT_FOUND");
    }

    @Test
    void groupsMajorsWithoutLosingDatabaseOrder() {
        when(mapper.majors()).thenReturn(List.of(
                new PublicPortalMapper.MajorRow(1, "计算机科学", "工学"),
                new PublicPortalMapper.MajorRow(2, "软件工程", "工学"),
                new PublicPortalMapper.MajorRow(3, "汉语言文学", "文学")));

        var result = service.majors();

        assertThat(result).extracting(PublicPortalViews.MajorGroup::label)
                .containsExactly("工学", "文学");
        assertThat(result.get(0).options())
                .extracting(PublicPortalViews.Major::name)
                .containsExactly("计算机科学", "软件工程");
    }
}
