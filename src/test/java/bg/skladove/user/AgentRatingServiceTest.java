
package bg.skladove.user;

import bg.skladove.service.AgentRatingService;

import bg.skladove.enums.Role;
import bg.skladove.model.AgentRating;
import bg.skladove.model.AppUser;
import bg.skladove.repository.AgentRatingRepository;
import bg.skladove.repository.AppUserRepository;
import bg.skladove.service.RentalService;
import bg.skladove.model.RentalContract;
import bg.skladove.repository.RentalContractRepository;
import bg.skladove.enums.RentalStatus;
import bg.skladove.model.Warehouse;
import bg.skladove.repository.WarehouseRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@Transactional
class AgentRatingServiceTest {

    @Autowired
    private RentalService rentalService;

    private int contractCounter = 0;

    @Autowired
    private AgentRatingService ratingService;

    @Autowired
    private AgentRatingRepository ratings;

    @Autowired
    private RentalContractRepository contracts;

    @Autowired
    private AppUserRepository users;

    @Autowired
    private WarehouseRepository warehouses;

    private AppUser owner;
    private AppUser otherOwner;
    private AppUser agent;
    private Warehouse warehouse;

    @BeforeEach
    void setUp() {
        owner = users.save(new AppUser(
                "rating-owner", "password", "Rating Owner", Role.OWNER));

        otherOwner = users.save(new AppUser(
                "rating-other-owner", "password", "Other Owner", Role.OWNER));

        agent = users.save(new AppUser(
                "rating-agent", "password", "Rating Agent", Role.AGENT));

        warehouse = new Warehouse();
        warehouse.setName("Rating Test Warehouse");
        warehouse.setAddress("Varna");
        warehouse.setArea(200.0);
        warehouse.setOwner(owner);
        warehouse.getAgents().add(agent);
        warehouse = warehouses.save(warehouse);
    }

    private RentalContract createContract(RentalStatus status) {
        LocalDate startDate = LocalDate.of(2027, 1, 1)
                .plusDays(contractCounter * 40L);

        contractCounter++;

        RentalContract contract = rentalService.createRequest(
                warehouse.getId(),
                agent.getId(),
                "Test Tenant",
                null,
                null,
                startDate,
                startDate.plusDays(10),
                new BigDecimal("1000.00")
        );

        contract.setStatus(status);

        return contracts.save(contract);
    }

    @Test
    void ownerCanSubmitValidRating() {
        RentalContract contract = createContract(RentalStatus.COMPLETED);

        AgentRating rating = ratingService.submitRating(
                contract.getId(), owner.getUsername(), 5, "Excellent agent");

        assertThat(rating.getId()).isNotNull();
        assertThat(rating.getScore()).isEqualTo(5);
        assertThat(rating.getComment()).isEqualTo("Excellent agent");
        assertThat(rating.getCreatedAt()).isNotNull();

        assertThat(ratings.existsByRentalContractId(contract.getId())).isTrue();
        assertThat(users.findById(agent.getId()).orElseThrow().getRating())
                .isEqualTo(5.0);
    }

    @Test
    void ratingCommentIsTrimmed() {
        RentalContract contract = createContract(RentalStatus.COMPLETED);

        AgentRating rating = ratingService.submitRating(
                contract.getId(), owner.getUsername(), 4, "  Very good  ");

        assertThat(rating.getComment()).isEqualTo("Very good");
    }

    @Test
    void blankCommentIsStoredAsNull() {
        RentalContract contract = createContract(RentalStatus.COMPLETED);

        AgentRating rating = ratingService.submitRating(
                contract.getId(), owner.getUsername(), 4, "   ");

        assertThat(rating.getComment()).isNull();
    }

    @Test
    void ratingBelowOneIsRejected() {
        RentalContract contract = createContract(RentalStatus.COMPLETED);

        assertThatThrownBy(() -> ratingService.submitRating(
                contract.getId(), owner.getUsername(), 0, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void ratingAboveFiveIsRejected() {
        RentalContract contract = createContract(RentalStatus.COMPLETED);

        assertThatThrownBy(() -> ratingService.submitRating(
                contract.getId(), owner.getUsername(), 6, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void nullRatingIsRejected() {
        RentalContract contract = createContract(RentalStatus.COMPLETED);

        assertThatThrownBy(() -> ratingService.submitRating(
                contract.getId(), owner.getUsername(), null, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void nonOwnerCannotSubmitRating() {
        RentalContract contract = createContract(RentalStatus.COMPLETED);

        assertThatThrownBy(() -> ratingService.submitRating(
                contract.getId(), agent.getUsername(), 5, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Само собственици могат да оценяват агенти.");
    }

    @Test
    void otherOwnerCannotRateContract() {
        RentalContract contract = createContract(RentalStatus.COMPLETED);

        assertThatThrownBy(() -> ratingService.submitRating(
                contract.getId(), otherOwner.getUsername(), 5, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Нямате право да оценявате този наем.");
    }

    @Test
    void pendingContractCannotBeRated() {
        RentalContract contract =
                createContract(RentalStatus.PENDING_OWNER_APPROVAL);

        assertThatThrownBy(() -> ratingService.submitRating(
                contract.getId(), owner.getUsername(), 5, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Може да оценявате само приключени наеми.");
    }

    @Test
    void sameContractCannotBeRatedTwice() {
        RentalContract contract = createContract(RentalStatus.COMPLETED);

        ratingService.submitRating(
                contract.getId(), owner.getUsername(), 5, null);

        assertThatThrownBy(() -> ratingService.submitRating(
                contract.getId(), owner.getUsername(), 4, null))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Този наем вече е оценен.");
    }

    @Test
    void averageRatingIsRecalculated() {
        RentalContract first = createContract(RentalStatus.COMPLETED);
        RentalContract second = createContract(RentalStatus.COMPLETED);

        ratingService.submitRating(
                first.getId(), owner.getUsername(), 5, null);

        ratingService.submitRating(
                second.getId(), owner.getUsername(), 3, null);

        AppUser updatedAgent = users.findById(agent.getId()).orElseThrow();

        assertThat(updatedAgent.getRating()).isEqualTo(4.0);
    }

    @Test
    void onlyCompletedAndUnratedContractsAreRateable() {
        RentalContract completed = createContract(RentalStatus.COMPLETED);
        createContract(RentalStatus.ACTIVE);
        createContract(RentalStatus.PENDING_OWNER_APPROVAL);

        ratingService.submitRating(
                completed.getId(), owner.getUsername(), 5, null);

        List<RentalContract> rateable =
                ratingService.findRateableContracts(owner.getUsername());

        assertThat(rateable).isEmpty();
    }

    @Test
    void completedUnratedContractAppearsAsRateable() {
        RentalContract completed = createContract(RentalStatus.COMPLETED);

        List<RentalContract> rateable =
                ratingService.findRateableContracts(owner.getUsername());

        assertThat(rateable)
                .extracting(RentalContract::getId)
                .containsExactly(completed.getId());
    }
}
