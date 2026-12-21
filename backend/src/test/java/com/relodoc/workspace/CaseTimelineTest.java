package com.relodoc.workspace;

import static org.assertj.core.api.Assertions.*;

import com.relodoc.cases.*;
import com.relodoc.template.*;
import com.relodoc.user.*;

import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.*;

class CaseTimelineTest {
    private RelocationCase c(String country) {
        var u = new User("timeline@example.test", "hash", "Applicant", UserRole.USER);
        var t = new RequirementTemplate(country, "Route", "", u);
        org.springframework.test.util.ReflectionTestUtils.setField(t, "version", 0L);
        return new RelocationCase(u, t, "Case");
    }

    @Test
    void registrationStartsAtMoveInAndCountsCalendarDaysRatherThanSkippingWeekend() {
        var c = c("AT");
        c.setTravelDates(LocalDate.of(2027, 1, 1), LocalDate.of(2027, 1, 8));
        var v = CaseTimeline.create(c, LocalDate.of(2026, 12, 18));
        assertThat(v.moveInAssumed()).isFalse();
        assertThat(
                        v.events().stream()
                                .filter(e -> e.kind().equals("REGISTRATION"))
                                .findFirst()
                                .orElseThrow()
                                .date())
                .isEqualTo(LocalDate.of(2027, 1, 11));
    }

    @Test
    void germanyUsesTwoWeeksAndArrivalFallbackIsExplicit() {
        var c = c("DE");
        c.setTravelDates(LocalDate.of(2027, 1, 31), null);
        var v = CaseTimeline.create(c, LocalDate.of(2026, 12, 18));
        assertThat(v.moveInAssumed()).isTrue();
        assertThat(
                        v.events().stream()
                                .filter(e -> e.kind().equals("REGISTRATION"))
                                .findFirst()
                                .orElseThrow()
                                .date())
                .isEqualTo(LocalDate.of(2027, 2, 14));
    }

    @Test
    void unknownRouteDoesNotInventRegistrationDeadline() {
        var c = c("ES");
        c.setTravelDates(LocalDate.of(2027, 1, 1), null);
        assertThat(CaseTimeline.create(c, LocalDate.of(2026, 12, 18)).events())
                .noneMatch(e -> e.kind().equals("REGISTRATION"));
    }

    @Test
    void familyStepsKeepMemberLinkAndRealDependenciesWithoutInventedFreshness() {
        var c = c("AT");
        var member = new CaseMember(c, CaseMember.Role.CHILD, "Alex");
        c.addFamilyMember(member);
        assertThat(c.getItems()).hasSize(3);
        assertThat(c.getItems()).allMatch(i -> i.getMember() == member && i.isDocumentRequired());
        var birth = c.getItems().get(1);
        assertThat(birth.getKnowledge().dependsOnPositions()).containsExactly(1);
        assertThat(birth.isRequiresApostille()).isTrue();
        assertThat(birth.isRequiresTranslation()).isTrue();
        assertThat(birth.getKnowledge().validityDays()).isNull();
        assertThat(birth.getLocalization().en().title()).isEqualTo("Child birth certificate");
    }

    @Test
    void removingPrimaryIsRejectedAndIllegalLegalizationMarksAreRejected() {
        var c = c("AT");
        assertThatThrownBy(() -> c.primaryMember().remove(Instant.now()))
                .isInstanceOf(IllegalStateException.class);
        var m = new CaseMember(c, CaseMember.Role.SPOUSE, "Partner");
        c.addFamilyMember(m);
        assertThatThrownBy(() -> c.getItems().get(0).markLegalization(true, false))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void tokenHashIsDeterministicSha256AndDoesNotPersistPlaintext() {
        String token = "a".repeat(43);
        assertThat(ShareService.hash(token))
                .hasSize(64)
                .matches("[0-9a-f]{64}")
                .isNotEqualTo(token);
        assertThat(ShareService.hash(token))
                .isEqualTo(ShareService.hash(token))
                .isNotEqualTo(ShareService.hash("b".repeat(43)));
    }
}
