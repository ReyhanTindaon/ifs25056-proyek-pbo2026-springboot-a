package org.delcom.ifs25056springboot.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H2;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.html.Span;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.datetimepicker.DateTimePicker;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.textfield.IntegerField;
import org.delcom.ifs25056springboot.adapter.presenter.KapsulKunciPresenter;
import org.delcom.ifs25056springboot.domain.entity.ReleaseCondition;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.entity.Vault;
import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.domain.entity.VaultMessage;
import org.delcom.ifs25056springboot.domain.entity.VaultShareSnapshot;
import org.delcom.ifs25056springboot.domain.entity.VaultStatus;
import org.delcom.ifs25056springboot.domain.exception.DomainException;
import org.delcom.ifs25056springboot.usecase.VaultMessageUseCase;
import org.delcom.ifs25056springboot.usecase.VaultUseCase;
import org.delcom.ifs25056springboot.usecase.ReleaseUseCase;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

public class VaultMessagePanel extends VerticalLayout {
    private final int vaultId;
    private final User actor;
    private final VaultUseCase vaultUseCase;
    private final VaultMessageUseCase messageUseCase;
    private final ReleaseUseCase releaseUseCase;
    private final Clock clock;
    private final List<VaultMember> members;
    private final Grid<VaultMessage> grid = new Grid<>();
    private final Grid<VaultShareSnapshot> snapshotGrid = new Grid<>();
    private final Paragraph emptyState = new Paragraph("Belum ada pesan.");
    private final Paragraph errorState = new Paragraph();
    private final Paragraph statusLabel = new Paragraph();
    private final Paragraph progressText = new Paragraph();
    private final Select<ReleaseCondition.Type> conditionType = new Select<>();
    private final DateTimePicker releaseAt = new DateTimePicker("Tanggal dan waktu rilis");
    private final IntegerField inactivityDays = new IntegerField("Hari tanpa check-in");
    private final IntegerField guardianThreshold = new IntegerField("Persetujuan wajib");
    private final Button saveCondition = new Button("Simpan kondisi rilis");
    private final Button checkInButton = new Button("Check-in sekarang");
    private final ComboBox<VaultMember> guardianPicker = new ComboBox<>("Wali yang menyetujui");
    private final Button approveButton = new Button("Setuju");
    private final Button cancelVaultButton = new Button("Batalkan kapsul");
    private final Button addButton = new Button("Tulis pesan");
    private final Button sealButton = new Button("Segel Kapsul");
    private final KapsulKunciPresenter presenter = new KapsulKunciPresenter();
    private Vault vault;

    public VaultMessagePanel(int vaultId, User actor, Vault vault, List<VaultMember> members,
                             VaultUseCase vaultUseCase, VaultMessageUseCase messageUseCase,
                             ReleaseUseCase releaseUseCase, Clock clock) {
        this.vaultId = vaultId;
        this.actor = actor;
        this.vault = vault;
        this.members = List.copyOf(members);
        this.vaultUseCase = vaultUseCase;
        this.messageUseCase = messageUseCase;
        this.releaseUseCase = releaseUseCase;
        this.clock = clock;
        setWidthFull();
        add(new H2("Pesan & Jadwal"));
        configureGrid();
        configureReleaseControls();
        addButton.addClickListener(event -> openMessageDialog(null));
        sealButton.addClickListener(event -> openSealDialog());
        saveCondition.addClickListener(event -> persistCondition());
        checkInButton.addClickListener(event -> checkIn());
        approveButton.addClickListener(event -> approve());
        cancelVaultButton.addClickListener(event -> openCancelDialog());
        HorizontalLayout actions = new HorizontalLayout(addButton, sealButton, checkInButton,
                guardianPicker, approveButton, cancelVaultButton);
        actions.addClassName("kk-responsive-row");
        errorState.setVisible(false);
        emptyState.setVisible(false);
        addClassName("kk-view-content");
        add(statusLabel, progressText, conditionType, releaseAt, inactivityDays, guardianThreshold,
                saveCondition, actions, errorState, grid, emptyState, new H2("Snapshot porsi final"), snapshotGrid);
        updateActions();
        refresh();
    }

    public void refresh() {
        errorState.setVisible(false);
        try {
            vault = vaultUseCase.getVault(vaultId, actor);
            grid.setItems(messageUseCase.list(vaultId, actor));
            emptyState.setVisible(grid.getListDataView().getItemCount() == 0);
            statusLabel.setText("Status: " + releaseUseCase.statusLabel(vaultId, actor));
            progressText.setText(releaseUseCase.progressText(vaultId, actor, LocalDateTime.now(clock)));
            snapshotGrid.setItems(releaseUseCase.listSnapshots(vaultId, actor));
            updateConditionFields();
            updateActions();
        } catch (DomainException | IllegalStateException exception) {
            ViewKit.error(errorState, "Pesan dan jadwal tidak dapat dimuat saat ini.");
            grid.setItems(List.of());
            emptyState.setVisible(true);
            snapshotGrid.setItems(List.of());
        }
    }

    private void configureGrid() {
        grid.addColumn(VaultMessage::getTitle).setHeader("Judul");
        grid.addColumn(message -> recipientName(message.getRecipientMemberId())).setHeader("Penerima");
        grid.addColumn(message -> vault.getStatus() == VaultStatus.RELEASED ? "Dapat dibuka" : "Terkunci")
                .setHeader("Isi pesan");
        grid.addComponentColumn(message -> vault.getStatus() == VaultStatus.RELEASED
                ? new Button("Buka", event -> openBody(message))
                : new Span("Terkunci")).setHeader("Baca");
        grid.addComponentColumn(message -> new HorizontalLayout(
                new Button("Ubah", event -> openMessageDialog(message)),
                new Button("Hapus", event -> deleteMessage(message))))
                .setHeader("Aksi").setWidth("12rem").setFlexGrow(0);
        grid.setWidthFull();
        grid.setAllRowsVisible(true);
        grid.setMinHeight("7rem");
        grid.getElement().setAttribute("aria-label", "Daftar pesan kapsul");
        snapshotGrid.addColumn(snapshot -> members.stream()
                .filter(member -> member.getId() == snapshot.memberId()).map(VaultMember::getName)
                .findFirst().orElse("Anggota tidak ditemukan")).setHeader("Anggota");
        snapshotGrid.addColumn(snapshot -> presenter.formatPercent(snapshot.percent())).setHeader("Porsi final");
        snapshotGrid.setWidthFull();
        snapshotGrid.setAllRowsVisible(true);
        snapshotGrid.setMinHeight("7rem");
        snapshotGrid.getElement().setAttribute("aria-label", "Snapshot porsi final");
    }

    private void configureReleaseControls() {
        conditionType.setLabel("Kondisi rilis");
        conditionType.setItems(ReleaseCondition.Type.values());
        conditionType.setItemLabelGenerator(type -> switch (type) {
            case DATE -> "Tanggal dan waktu";
            case INACTIVITY -> "Tidak check-in";
            case GUARDIAN_APPROVAL -> "Persetujuan wali";
        });
        inactivityDays.setMin(1);
        inactivityDays.setMax(365);
        guardianThreshold.setMin(1);
        guardianPicker.setItemLabelGenerator(VaultMember::getName);
        conditionType.addValueChangeListener(event -> updateConditionFields());
        saveCondition.setVisible(false);
        checkInButton.setVisible(false);
        guardianPicker.setVisible(false);
        approveButton.setVisible(false);
        cancelVaultButton.setVisible(false);
        snapshotGrid.setVisible(false);
    }

    private void updateConditionFields() {
        ReleaseCondition.Type type = conditionType.getValue();
        boolean draft = vault.getStatus() == VaultStatus.DRAFT;
        releaseAt.setVisible(draft && type == ReleaseCondition.Type.DATE);
        inactivityDays.setVisible(draft && type == ReleaseCondition.Type.INACTIVITY);
        guardianThreshold.setVisible(draft && type == ReleaseCondition.Type.GUARDIAN_APPROVAL);
        saveCondition.setVisible(draft);
        ReleaseCondition condition = vault.getReleaseCondition();
        if (condition != null) {
            conditionType.setValue(condition.type());
            releaseAt.setValue(condition.releaseAt());
            inactivityDays.setValue(condition.inactivityDays());
            guardianThreshold.setValue(condition.requiredApprovals());
        }
    }

    private void updateActions() {
        boolean draft = vault.getStatus() == VaultStatus.DRAFT;
        boolean sealed = vault.getStatus() == VaultStatus.SEALED;
        boolean inactivity = sealed && vault.getReleaseCondition() != null
                && vault.getReleaseCondition().type() == ReleaseCondition.Type.INACTIVITY;
        boolean guardianApproval = sealed && vault.getReleaseCondition() != null
                && vault.getReleaseCondition().type() == ReleaseCondition.Type.GUARDIAN_APPROVAL;
        addButton.setEnabled(draft || sealed);
        sealButton.setVisible(draft);
        sealButton.setEnabled(draft);
        saveCondition.setVisible(draft);
        checkInButton.setVisible(inactivity);
        guardianPicker.setVisible(guardianApproval);
        approveButton.setVisible(guardianApproval);
        cancelVaultButton.setVisible(sealed);
        snapshotGrid.setVisible(vault.getStatus() == VaultStatus.RELEASED);
        guardianPicker.setItems(guardianApproval ? releaseUseCase.listGuardians(vaultId, actor) : List.of());
    }

    private void persistCondition() {
        try {
            ReleaseCondition condition = switch (conditionType.getValue()) {
                case DATE -> ReleaseCondition.date(releaseAt.getValue());
                case INACTIVITY -> ReleaseCondition.inactivity(inactivityDays.getValue() == null
                        ? 0 : inactivityDays.getValue());
                case GUARDIAN_APPROVAL -> ReleaseCondition.guardianApproval(guardianThreshold.getValue() == null
                        ? 0 : guardianThreshold.getValue());
            };
            vault = releaseUseCase.setCondition(vaultId, actor, condition);
            ViewKit.success("Kondisi rilis tersimpan");
            refresh();
        } catch (DomainException | NullPointerException exception) {
            ViewKit.error(exception instanceof DomainException
                    ? exception.getMessage() : "Pilih jenis dan parameter kondisi rilis");
        }
    }

    private void checkIn() {
        try {
            vault = releaseUseCase.checkIn(vaultId, actor);
            ViewKit.success("Check-in berhasil");
            refresh();
        } catch (DomainException exception) {
            ViewKit.error(exception.getMessage());
        }
    }

    private void approve() {
        VaultMember guardian = guardianPicker.getValue();
        if (guardian == null) {
            ViewKit.error("Pilih wali yang menyetujui");
            return;
        }
        try {
            releaseUseCase.approve(vaultId, actor, guardian.getId());
            guardianPicker.clear();
            ViewKit.success("Persetujuan wali tersimpan");
            refresh();
        } catch (DomainException exception) {
            ViewKit.error(exception.getMessage());
        }
    }

    private void openCancelDialog() {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Batalkan kapsul?");
        dialog.add(new Paragraph("Kapsul yang dibatalkan tidak akan dirilis."));
        Button confirm = new Button("Ya, batalkan", event -> {
            try {
                vault = releaseUseCase.cancel(vaultId, actor);
                dialog.close();
                ViewKit.success("Kapsul dibatalkan");
                refresh();
            } catch (DomainException exception) {
                ViewKit.error(exception.getMessage());
            }
        });
        dialog.add(new HorizontalLayout(confirm, new Button("Kembali", event -> dialog.close())));
        dialog.open();
    }

    private void openBody(VaultMessage message) {
        try {
            Dialog dialog = new Dialog();
            dialog.setHeaderTitle(message.getTitle());
            dialog.add(new Paragraph(messageUseCase.readBody(vaultId, message.getId(), actor)));
            dialog.add(new Button("Tutup", event -> dialog.close()));
            dialog.open();
        } catch (DomainException exception) {
            ViewKit.error(exception.getMessage());
        }
    }

    private String recipientName(Integer recipientId) {
        if (recipientId == null) {
            return "Semua anggota";
        }
        return members.stream().filter(member -> member.getId() == recipientId)
                .map(VaultMember::getName).findFirst().orElse("Anggota tidak ditemukan");
    }

    private void openMessageDialog(VaultMessage message) {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle(message == null ? "Tulis pesan" : "Ubah pesan");
        TextField title = new TextField("Judul");
        title.setMaxLength(150);
        TextArea body = new TextArea("Isi pesan");
        body.setMaxLength(5000);
        ComboBox<VaultMember> recipient = new ComboBox<>("Penerima");
        recipient.setItems(members);
        recipient.setItemLabelGenerator(VaultMember::getName);
        recipient.setClearButtonVisible(true);
        recipient.setPlaceholder("Semua anggota");
        if (message != null) {
            title.setValue(message.getTitle());
            body.setPlaceholder("Isi pesan lama tidak ditampilkan. Masukkan isi pengganti.");
            recipient.setValue(members.stream()
                    .filter(member -> Integer.valueOf(member.getId()).equals(message.getRecipientMemberId()))
                    .findFirst().orElse(null));
        }
        Button save = new Button("Simpan", event -> {
            try {
                Integer recipientId = recipient.getValue() == null ? null : recipient.getValue().getId();
                if (message == null) {
                    messageUseCase.write(vaultId, actor, recipientId, title.getValue(), body.getValue());
                } else {
                    messageUseCase.update(vaultId, message.getId(), actor, recipientId,
                            title.getValue(), body.getValue());
                }
                dialog.close();
                ViewKit.success("Pesan tersimpan");
                refresh();
            } catch (DomainException exception) {
                ViewKit.error(exception.getMessage());
            }
        });
        Button cancel = new Button("Batal", event -> dialog.close());
        dialog.add(new VerticalLayout(title, body, recipient, new HorizontalLayout(save, cancel)));
        dialog.open();
    }

    private void deleteMessage(VaultMessage message) {
        try {
            messageUseCase.delete(vaultId, message.getId(), actor);
            ViewKit.success("Pesan dihapus");
            refresh();
        } catch (DomainException exception) {
            ViewKit.error(exception.getMessage());
        }
    }

    private void openSealDialog() {
        Dialog dialog = new Dialog();
        dialog.setHeaderTitle("Segel kapsul?");
        dialog.add(new Paragraph("Setelah disegel, porsi hak tidak dapat diubah selain melalui proses keluar anggota."));
        Button confirm = new Button("Segel", event -> {
            try {
                vault = vaultUseCase.seal(vaultId, actor);
                dialog.close();
                ViewKit.success("Kapsul berhasil disegel");
                refresh();
            } catch (DomainException exception) {
                ViewKit.error(exception.getMessage());
            }
        });
        dialog.add(new HorizontalLayout(confirm, new Button("Batal", event -> dialog.close())));
        dialog.open();
    }
}
