package edu.sst.volunteershifthub;

import edu.sst.volunteershifthub.entity.OrganizerProfile;
import edu.sst.volunteershifthub.entity.VolunteerShift;
import edu.sst.volunteershifthub.repository.OrganizerProfileRepository;
import edu.sst.volunteershifthub.repository.VolunteerShiftRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
class RepositoryTests {

    @Autowired
    private OrganizerProfileRepository organizerProfileRepository;

    @Autowired
    private VolunteerShiftRepository volunteerShiftRepository;

    @Test
    void organizerFindByEmailIgnoreCaseMatchesRegardlessOfCase() {
        OrganizerProfile profile = new OrganizerProfile();
        profile.setOrganizationName("River Cleanup Collective");
        profile.setEmail("river-team@example.test");
        profile.setMission("Organizes riverside cleanups");
        profile.setTags(List.of("environment"));
        organizerProfileRepository.saveAndFlush(profile);

        Optional<OrganizerProfile> exact = organizerProfileRepository.findByEmailIgnoreCase("river-team@example.test");
        Optional<OrganizerProfile> upper = organizerProfileRepository.findByEmailIgnoreCase("RIVER-TEAM@EXAMPLE.TEST");
        Optional<OrganizerProfile> missing = organizerProfileRepository.findByEmailIgnoreCase("unknown@example.test");

        assertThat(exact).isPresent();
        assertThat(upper).isPresent();
        assertThat(upper.get().getId()).isEqualTo(exact.get().getId());
        assertThat(missing).isEmpty();
    }

    @Test
    void organizerFindDistinctByTagIsCaseInsensitiveDistinctAndPaginated() {
        OrganizerProfile p1 = new OrganizerProfile();
        p1.setOrganizationName("River Cleanup Collective");
        p1.setEmail("river-team@example.test");
        p1.setMission("Organizes riverside cleanups");
        p1.setTags(List.of("environment", "Environment", "water"));
        organizerProfileRepository.saveAndFlush(p1);

        OrganizerProfile p2 = new OrganizerProfile();
        p2.setOrganizationName("Eco Guardians");
        p2.setEmail("eco@example.test");
        p2.setMission("Protects local watersheds");
        p2.setTags(List.of("ENVIRONMENT"));
        organizerProfileRepository.saveAndFlush(p2);

        Pageable page0 = PageRequest.of(0, 1, Sort.by(Sort.Direction.ASC, "id"));
        Page<OrganizerProfile> firstPage = organizerProfileRepository.findDistinctByTag("EnViRoNmEnT", page0);
        Page<OrganizerProfile> empty = organizerProfileRepository.findDistinctByTag("nonexistent", page0);

        assertThat(firstPage.getTotalElements()).isEqualTo(2);
        assertThat(firstPage.getTotalPages()).isEqualTo(2);
        assertThat(firstPage.getContent()).hasSize(1);
        assertThat(firstPage.getContent().get(0).getOrganizationName()).isEqualTo("River Cleanup Collective");
        assertThat(empty.getContent()).isEmpty();
        assertThat(empty.getTotalElements()).isZero();
        assertThat(empty.getTotalPages()).isZero();
    }

    @Test
    void shiftFindDistinctByTagIsCaseInsensitiveDistinctAndPaginated() {
        OrganizerProfile owner = new OrganizerProfile();
        owner.setOrganizationName("River Cleanup Collective");
        owner.setEmail("river-team@example.test");
        owner.setMission("Organizes riverside cleanups");
        owner.setTags(List.of("environment"));
        owner = organizerProfileRepository.saveAndFlush(owner);

        VolunteerShift shift1 = new VolunteerShift();
        shift1.setTitle("Riverside sorting shift");
        shift1.setDescription("Saturday 09:00 at the east entrance");
        shift1.setTags(List.of("cleanup", "Cleanup"));
        shift1.setOwner(owner);
        volunteerShiftRepository.saveAndFlush(shift1);

        VolunteerShift shift2 = new VolunteerShift();
        shift2.setTitle("Canal bank cleanup");
        shift2.setDescription("Sunday 10:00 at the canal bridge");
        shift2.setTags(List.of("CLEANUP"));
        shift2.setOwner(owner);
        volunteerShiftRepository.saveAndFlush(shift2);

        Pageable page0 = PageRequest.of(0, 1, Sort.by(Sort.Direction.ASC, "id"));
        Page<VolunteerShift> matches = volunteerShiftRepository.findDistinctByTag("ClEaNuP", page0);
        Page<VolunteerShift> empty = volunteerShiftRepository.findDistinctByTag("other", page0);

        assertThat(matches.getTotalElements()).isEqualTo(2);
        assertThat(matches.getTotalPages()).isEqualTo(2);
        assertThat(matches.getContent()).hasSize(1);
        assertThat(matches.getContent().get(0).getTitle()).isEqualTo("Riverside sorting shift");
        assertThat(empty.getContent()).isEmpty();
        assertThat(empty.getTotalElements()).isZero();
    }

    @Test
    void shiftFindByOwnerIdReturnsOnlyOwnersShiftsPaginated() {
        OrganizerProfile owner1 = new OrganizerProfile();
        owner1.setOrganizationName("River Cleanup Collective");
        owner1.setEmail("river-team@example.test");
        owner1.setMission("Organizes riverside cleanups");
        owner1.setTags(List.of("environment"));
        owner1 = organizerProfileRepository.saveAndFlush(owner1);

        OrganizerProfile owner2 = new OrganizerProfile();
        owner2.setOrganizationName("Park Friends");
        owner2.setEmail("parks@example.test");
        owner2.setMission("Maintains city parks");
        owner2.setTags(List.of("parks"));
        owner2 = organizerProfileRepository.saveAndFlush(owner2);

        VolunteerShift shift1 = new VolunteerShift();
        shift1.setTitle("Riverside sorting shift");
        shift1.setDescription("Saturday 09:00 at the east entrance");
        shift1.setTags(List.of("cleanup"));
        shift1.setOwner(owner1);
        volunteerShiftRepository.saveAndFlush(shift1);

        VolunteerShift shift2 = new VolunteerShift();
        shift2.setTitle("Tree planting");
        shift2.setDescription("Sunday 10:00 at central park");
        shift2.setTags(List.of("planting"));
        shift2.setOwner(owner2);
        volunteerShiftRepository.saveAndFlush(shift2);

        Pageable pageable = PageRequest.of(0, 10, Sort.by(Sort.Direction.ASC, "id"));
        Page<VolunteerShift> owner1Shifts = volunteerShiftRepository.findByOwner_Id(owner1.getId(), pageable);

        assertThat(owner1Shifts.getTotalElements()).isEqualTo(1);
        assertThat(owner1Shifts.getContent()).hasSize(1);
        assertThat(owner1Shifts.getContent().get(0).getTitle()).isEqualTo("Riverside sorting shift");
        assertThat(volunteerShiftRepository.findByOwner_Id(99999L, pageable).getContent()).isEmpty();
    }
}
