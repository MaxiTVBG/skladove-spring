
package bg.skladove.report;

import bg.skladove.service.AgentReportService;

import bg.skladove.model.RentalContract;
import bg.skladove.repository.RentalContractRepository;
import bg.skladove.service.RentalService;
import bg.skladove.enums.RentalStatus;
import bg.skladove.model.AppUser;
import bg.skladove.repository.AppUserRepository;
import bg.skladove.enums.Role;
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
class AgentReportServiceTest {

    @Autowired
    private AgentReportService reportService;

    @Autowired
    private RentalService rentalService;

    @Autowired
    private RentalContractRepository contracts;

    @Autowired
    private AppUserRepository users;

    @Autowired
    private WarehouseRepository warehouses;

    private AppUser owner;
    private AppUser agent;
    private AppUser otherAgent;
    private AppUser admin;
    private Warehouse warehouse;

    private int contractCounter;

    @BeforeEach
    void setUp() {
        contractCounter = 0;

        owner = users.save(new AppUser(
                "report-owner", "password", "Report Owner", Role.OWNER));

        agent = users.save(new AppUser(
                "report-agent", "password", "Report Agent", Role.AGENT));

        otherAgent = users.save(new AppUser(
                "report-other-agent", "password",
                "Other Report Agent", Role.AGENT));

        admin = users.save(new AppUser(
                "report-admin", "password", "Report Admin", Role.ADMIN));

        warehouse = new Warehouse();
        warehouse.setName("Report Test Warehouse");
        warehouse.setAddress("Varna");
        warehouse.setArea(200.0);
        warehouse.setOwner(owner);
        warehouse.getAgents().add(agent);
        warehouse.getAgents().add(otherAgent);

        warehouse = warehouses.save(warehouse);
    }

    private RentalContract createContract(
            AppUser contractAgent,
            RentalStatus status) {

        LocalDate startDate = LocalDate.of(2027, 1, 1)
                .plusDays(contractCounter * 40L);

        contractCounter++;

        RentalContract contract = rentalService.createRequest(
                warehouse.getId(),
                contractAgent.getId(),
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
    void reportContainsCompletedContracts() {
        RentalContract completed =
                createContract(agent, RentalStatus.COMPLETED);

        List<RentalContract> result = reportService.getCompletedContracts(
                agent.getUsername(),
                LocalDate.now(),
                LocalDate.now()
        );

        assertThat(result)
                .extracting(RentalContract::getId)
                .containsExactly(completed.getId());
    }

    @Test
    void reportExcludesActiveAndPendingContracts() {
        createContract(agent, RentalStatus.ACTIVE);
        createContract(agent, RentalStatus.PENDING_OWNER_APPROVAL);

        List<RentalContract> result = reportService.getCompletedContracts(
                agent.getUsername(),
                LocalDate.now(),
                LocalDate.now()
        );

        assertThat(result).isEmpty();
    }

    @Test
    void reportExcludesContractsOutsideDateRange() {
        createContract(agent, RentalStatus.COMPLETED);

        List<RentalContract> result = reportService.getCompletedContracts(
                agent.getUsername(),
                LocalDate.now().plusDays(1),
                LocalDate.now().plusDays(1)
        );

        assertThat(result).isEmpty();
    }

    @Test
    void reportIncludesBothDateRangeBoundaries() {
        RentalContract completed =
                createContract(agent, RentalStatus.COMPLETED);

        LocalDate today = LocalDate.now();

        List<RentalContract> result = reportService.getCompletedContracts(
                agent.getUsername(), today, today
        );

        assertThat(result)
                .extracting(RentalContract::getId)
                .containsExactly(completed.getId());
    }

    @Test
    void reportContainsOnlyRequestedAgentsContracts() {
        RentalContract first =
                createContract(agent, RentalStatus.COMPLETED);

        createContract(otherAgent, RentalStatus.COMPLETED);

        List<RentalContract> result = reportService.getCompletedContracts(
                agent.getUsername(),
                LocalDate.now(),
                LocalDate.now()
        );

        assertThat(result)
                .extracting(RentalContract::getId)
                .containsExactly(first.getId());
    }

    @Test
    void invalidDateRangeIsRejected() {
        assertThatThrownBy(() -> reportService.getCompletedContracts(
                agent.getUsername(),
                LocalDate.now(),
                LocalDate.now().minusDays(1)
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Невалиден период за справката.");
    }

    @Test
    void nullDateRangeIsRejected() {
        assertThatThrownBy(() -> reportService.getCompletedContracts(
                agent.getUsername(), null, LocalDate.now()
        )).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void nonAgentCannotAccessReport() {
        assertThatThrownBy(() -> reportService.getCompletedContracts(
                admin.getUsername(),
                LocalDate.now(),
                LocalDate.now()
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(
                        "Само складови агенти могат да преглеждат тази справка.");
    }

    @Test
    void agentRatingIsReturnedCorrectly() {
        agent.setRating(4.5);
        users.save(agent);

        assertThat(reportService.getAgentRating(agent.getUsername()))
                .isEqualTo(4.5);
    }

    @Test
    void missingAgentRatingReturnsNull() {
        assertThat(reportService.getAgentRating(agent.getUsername()))
                .isNull();
    }

    @Test
    void nonAgentCannotRetrieveAgentRating() {
        assertThatThrownBy(() ->
                reportService.getAgentRating(admin.getUsername()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void unknownAgentIsRejected() {
        assertThatThrownBy(() ->
                reportService.getAgentRating("missing-agent"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Складовият агент не е намерен.");
    }
}
