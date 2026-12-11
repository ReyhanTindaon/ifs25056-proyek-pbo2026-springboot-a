package org.delcom.ifs25056springboot.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.select.Select;
import org.delcom.ifs25056springboot.adapter.presenter.KapsulKunciPresenter;
import org.delcom.ifs25056springboot.TestEnv;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.repository.IUserRepository;
import org.delcom.ifs25056springboot.usecase.ContributionUseCase;
import org.delcom.ifs25056springboot.usecase.VaultUseCase;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@SpringBootTest(properties = "app.vault-secret=" + TestEnv.VAULT_SECRET)
class ContributionLogPanelIntegrationTests {
    @Autowired
    private IUserRepository users;
    @Autowired
    private VaultUseCase vaultUseCase;
    @Autowired
    private ContributionUseCase contributionUseCase;

    @Test
    void seededVaultContributionPanelLoads() {
        User actor = users.findByUsername("admin").orElseThrow();
        var vault = vaultUseCase.listVaults(actor).stream()
                .filter(item -> item.getName().equals("Kapsul Demo Equity & Royalty"))
                .findFirst().orElseThrow();
        var members = vaultUseCase.listMembers(vault.getId(), actor);
        assertTrue(contributionUseCase.list(vault.getId(), actor, null, null, null).stream()
                .anyMatch(item -> item.getId() == 7));
        var pending = contributionUseCase.list(vault.getId(), actor, null, null, null).stream()
                .filter(item -> item.getStatus() == org.delcom.ifs25056springboot.domain.entity.ContributionStatus.PENDING)
                .findFirst().orElseThrow();
        ContributionLogPanel panel = new ContributionLogPanel(vault.getId(), actor, members,
                contributionUseCase, new KapsulKunciPresenter());

        assertDoesNotThrow(panel::refresh);
        assertEquals(3, panel.getChildren().filter(Grid.class::isInstance).count());
        assertEquals(10, panel.getChildren().count());
        HorizontalLayout filters = panel.getChildren().filter(HorizontalLayout.class::isInstance)
                .map(HorizontalLayout.class::cast).findFirst().orElseThrow();
        assertEquals(4, filters.getChildren().count());
        assertTrue(filters.getChildren().filter(Button.class::isInstance)
                .map(Button.class::cast).anyMatch(button -> button.getText().equals("Tambah kontribusi")));
        assertEquals(3, filters.getChildren().filter(Select.class::isInstance).count());
        Component pendingActions = panel.actions(pending);
        assertTrue(pendingActions.getChildren().flatMap(Component::getChildren)
                .filter(Button.class::isInstance)
                .map(Button.class::cast).anyMatch(button -> button.getText().equals("Setujui")));
        assertTrue(pendingActions.getChildren().flatMap(Component::getChildren)
                .filter(Button.class::isInstance)
                .map(Button.class::cast).anyMatch(button -> button.getText().equals("Tolak")));
    }

    @Test
    void dataFailureKeepsThePanelVisibleAndShowsFriendlyError() {
        ContributionUseCase failingUseCase = mock(ContributionUseCase.class);
        User actor = new User(1, "admin", "hash", "Admin", org.delcom.ifs25056springboot.domain.entity.Role.ADMIN,
                null);
        when(failingUseCase.list(eq(1), same(actor), isNull(), isNull(), isNull())).thenReturn(List.of());
        when(failingUseCase.summarize(eq(1), same(actor), isNull(), isNull(), isNull()))
                .thenThrow(new IllegalStateException("simulated failure"));
        ContributionLogPanel panel = new ContributionLogPanel(1, actor, List.of(),
                failingUseCase, new KapsulKunciPresenter());

        assertDoesNotThrow(panel::refresh);

        assertEquals(3, panel.getChildren().filter(Grid.class::isInstance).count());
        assertTrue(panel.getChildren().filter(Paragraph.class::isInstance)
                .map(Paragraph.class::cast)
                .anyMatch(paragraph -> paragraph.isVisible()
                        && paragraph.getText().contains("tidak dapat dimuat")));
        assertTrue(panel.getChildren().filter(Paragraph.class::isInstance)
                .map(Paragraph.class::cast)
                .anyMatch(paragraph -> paragraph.isVisible()
                        && paragraph.getText().equals("Belum ada kontribusi.")));
    }
}
