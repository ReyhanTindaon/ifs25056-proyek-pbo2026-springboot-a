package org.delcom.ifs25056springboot.framework.view;

import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.html.H3;
import com.vaadin.flow.component.html.Paragraph;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.select.Select;
import com.vaadin.flow.component.datepicker.DatePicker;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.component.upload.Upload;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.server.streams.UploadHandler;
import org.delcom.ifs25056springboot.adapter.presenter.KapsulKunciPresenter;
import org.delcom.ifs25056springboot.domain.entity.Contribution;
import org.delcom.ifs25056springboot.domain.entity.ContributionReview;
import org.delcom.ifs25056springboot.domain.entity.ContributionStatus;
import org.delcom.ifs25056springboot.domain.entity.ContributionType;
import org.delcom.ifs25056springboot.domain.entity.ReviewDecision;
import org.delcom.ifs25056springboot.domain.entity.User;
import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.domain.exception.DomainException;
import org.delcom.ifs25056springboot.usecase.ContributionUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

final class ContributionLogPanel extends VerticalLayout {
    private static final Logger LOGGER = LoggerFactory.getLogger(ContributionLogPanel.class);
    private final int vaultId;
    private final User actor;
    private final List<VaultMember> members;
    private final ContributionUseCase useCase;
    private final KapsulKunciPresenter presenter;
    private final Select<ContributionType> typeFilter = new Select<>();
    private final Select<ContributionStatus> statusFilter = new Select<>();
    private final Select<VaultMember> memberFilter = new Select<>();
    private final Grid<Contribution> grid = new Grid<>();
    private final Grid<ContributionReview> reviewsGrid = new Grid<>();
    private final Grid<ContributionUseCase.MemberSummary> summaryGrid = new Grid<>();
    private final Paragraph emptyState = new Paragraph("Belum ada kontribusi.");
    private final Paragraph loadError = new Paragraph("Log kontribusi tidak dapat dimuat. Silakan coba lagi.");
    private final Paragraph emptyAudit = new Paragraph("Pilih kontribusi untuk melihat jejak audit.");
    private final Map<Integer, String> memberNames;

    ContributionLogPanel(int vaultId, User actor, List<VaultMember> members,
                         ContributionUseCase useCase, KapsulKunciPresenter presenter) {
        this.vaultId = vaultId;
        this.actor = actor;
        this.members = List.copyOf(members);
        this.useCase = useCase;
        this.presenter = presenter;
        memberNames = members.stream().collect(Collectors.toMap(VaultMember::getId, VaultMember::getName));
        configureFilters();
        configureGrids();
        Button add = new Button("Tambah kontribusi", event -> openContributionDialog(null));
        add.addClassName("kk-touch-button");
        HorizontalLayout filters = new HorizontalLayout(typeFilter, statusFilter, memberFilter, add);
        filters.addClassName("kk-responsive-row");
        filters.setAlignItems(Alignment.END);
        loadError.setVisible(false);
        add(new H3("Log Kontribusi"), filters, loadError, emptyState, grid,
                new H3("Rekap per anggota"), summaryGrid,
                new H3("Jejak audit"), emptyAudit, reviewsGrid);
        addClassName("kk-view-content");
    }

    private static void configureGridSize(Grid<?> target, String label) {
        target.setAllRowsVisible(true);
        target.setMinHeight("7rem");
        target.setWidthFull();
        target.getElement().setAttribute("aria-label", label);
    }

    private void configureFilters() {
        typeFilter.setLabel("Jenis");
        typeFilter.setItems(ContributionType.values());
        typeFilter.setItemLabelGenerator(item -> item == null ? "Semua" : presenter.formatContributionType(item));
        typeFilter.setEmptySelectionCaption("Semua");
        typeFilter.setEmptySelectionAllowed(true);
        statusFilter.setLabel("Status");
        statusFilter.setItems(ContributionStatus.values());
        statusFilter.setItemLabelGenerator(item -> item == null ? "Semua" : presenter.formatContributionStatus(item));
        statusFilter.setEmptySelectionCaption("Semua");
        statusFilter.setEmptySelectionAllowed(true);
        memberFilter.setLabel("Anggota");
        memberFilter.setItems(members);
        memberFilter.setItemLabelGenerator(item -> item == null ? "Semua" : item.getName());
        memberFilter.setEmptySelectionCaption("Semua");
        memberFilter.setEmptySelectionAllowed(true);
        typeFilter.addValueChangeListener(event -> refresh());
        statusFilter.addValueChangeListener(event -> refresh());
        memberFilter.addValueChangeListener(event -> refresh());
    }

    private void configureGrids() {
        grid.setSelectionMode(Grid.SelectionMode.SINGLE);
        grid.addColumn(item -> memberNames.getOrDefault(item.getMemberId(), "Anggota tidak ditemukan"))
                .setHeader("Anggota");
        grid.addColumn(item -> presenter.formatContributionType(item.getType())).setHeader("Jenis");
        grid.addColumn(item -> item.getDate().toString()).setHeader("Tanggal");
        grid.addColumn(item -> item.getType() == ContributionType.HOURS
                ? item.getHours().toPlainString() + " jam" : presenter.formatRupiah(item.getAmount()))
                .setHeader("Nilai");
        grid.addColumn(item -> item.getDescription() == null ? "—" : item.getDescription())
                .setHeader("Deskripsi").setFlexGrow(1);
        grid.addColumn(item -> presenter.formatContributionStatus(item.getStatus())).setHeader("Status");
        grid.addComponentColumn(this::actions).setHeader("Aksi").setWidth("25rem").setFlexGrow(0);
        grid.setAllRowsVisible(true);
        grid.setMinHeight("7rem");
        grid.setWidthFull();
        grid.getElement().setAttribute("aria-label", "Daftar kontribusi kapsul");
        grid.asSingleSelect().addValueChangeListener(event -> showAudit(event.getValue()));

        configureReviewGrid(reviewsGrid);

        summaryGrid.addColumn(ContributionUseCase.MemberSummary::memberName).setHeader("Anggota");
        summaryGrid.addColumn(item -> item.verifiedHours().toPlainString() + " jam").setHeader("Jam terverifikasi");
        summaryGrid.addColumn(item -> presenter.formatRupiah(item.verifiedCapital()))
                .setHeader("Modal terverifikasi");
        summaryGrid.addColumn(item -> presenter.formatRupiah(item.verifiedIp()))
                .setHeader("IP terverifikasi");
        summaryGrid.addColumn(item -> presenter.formatRupiah(item.weightedValue())).setHeader("Total terbobot");
        summaryGrid.addColumn(ContributionUseCase.MemberSummary::pendingCount).setHeader("Menunggu");
        configureGridSize(summaryGrid, "Rekap kontribusi per anggota");
    }

    Component actions(Contribution contribution) {
        Button audit = new Button("Audit", event -> openAuditDialog(contribution));
        HorizontalLayout primaryActions = new HorizontalLayout(audit);
        primaryActions.addClassName("kk-grid-actions");
        if (contribution.getStatus() == ContributionStatus.PENDING) {
            primaryActions.add(new Button("Ubah", event -> openContributionDialog(contribution)),
                    new Button("Hapus", event -> delete(contribution)));
            Button approve = new Button("Setujui",
                    event -> openReviewDialog(contribution, ReviewDecision.APPROVE));
            approve.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
            Button reject = new Button("Tolak",
                    event -> openReviewDialog(contribution, ReviewDecision.REJECT));
            reject.addThemeVariants(ButtonVariant.LUMO_ERROR);
            HorizontalLayout reviewActions = new HorizontalLayout(approve, reject);
            reviewActions.addClassName("kk-grid-actions");
            reviewActions.setWidthFull();
            VerticalLayout actions = new VerticalLayout(primaryActions, reviewActions);
            actions.setPadding(false);
            actions.setSpacing(false);
            return actions;
        }
        return primaryActions;
    }

    void refresh() {
        try {
            Integer memberId = memberFilter.getValue() == null ? null : memberFilter.getValue().getId();
            List<Contribution> items = useCase.list(vaultId, actor, typeFilter.getValue(), statusFilter.getValue(),
                    memberId);
            List<ContributionUseCase.MemberSummary> summaries = useCase.summarize(vaultId, actor,
                    typeFilter.getValue(), statusFilter.getValue(), memberId);
            grid.setItems(items);
            summaryGrid.setItems(summaries);
            emptyState.setText("Belum ada kontribusi.");
            emptyState.setVisible(items.isEmpty());
            loadError.setVisible(false);
            Contribution selected = grid.asSingleSelect().getValue();
            if (selected != null) {
                showAudit(selected);
            } else {
                reviewsGrid.setItems(List.of());
                emptyAudit.setText("Pilih kontribusi untuk melihat jejak audit.");
                emptyAudit.setVisible(true);
            }
        } catch (RuntimeException exception) {
            LOGGER.error("Gagal memuat log kontribusi kapsul {}", vaultId, exception);
            ViewKit.error(loadError, "Log kontribusi tidak dapat dimuat. Silakan coba lagi.");
            grid.setItems(List.of());
            summaryGrid.setItems(List.of());
            reviewsGrid.setItems(List.of());
            emptyState.setText("Belum ada kontribusi.");
            emptyState.setVisible(true);
            emptyAudit.setText("Jejak audit tidak dapat dimuat saat ini.");
            emptyAudit.setVisible(true);
            loadError.setVisible(true);
        }
    }

    private void showAudit(Contribution contribution) {
        if (contribution == null) {
            reviewsGrid.setItems(List.of());
            emptyAudit.setVisible(true);
            return;
        }
        try {
            List<ContributionReview> items = useCase.auditTrail(vaultId, contribution.getId(), actor);
            reviewsGrid.setItems(items);
            emptyAudit.setVisible(items.isEmpty());
            emptyAudit.setText(items.isEmpty() ? "Belum ada keputusan review untuk kontribusi ini." : "");
        } catch (RuntimeException exception) {
            LOGGER.error("Gagal memuat jejak audit kontribusi {} pada kapsul {}",
                    contribution.getId(), vaultId, exception);
            ViewKit.error(emptyAudit, "Jejak audit tidak dapat dimuat saat ini.");
            reviewsGrid.setItems(List.of());
            emptyAudit.setText("Jejak audit tidak dapat dimuat saat ini.");
            emptyAudit.setVisible(true);
            loadError.setVisible(true);
        }
    }

    private void openContributionDialog(Contribution existing) {
        Select<ContributionType> type = new Select<>();
        type.setLabel("Jenis kontribusi");
        type.setItems(ContributionType.values());
        type.setItemLabelGenerator(presenter::formatContributionType);
        ComboBox<VaultMember> member = new ComboBox<>("Anggota");
        member.setItems(members);
        member.setItemLabelGenerator(VaultMember::getName);
        DatePicker date = new DatePicker("Tanggal");
        date.setValue(LocalDate.now());
        TextField hours = new TextField("Jam (0–24)");
        hours.setValueChangeMode(ValueChangeMode.EAGER);
        TextField amount = new TextField("Nominal / taksiran IP (Rp)");
        TextArea description = new TextArea("Deskripsi");
        UploadedEvidence uploadedEvidence = new UploadedEvidence();
        Upload upload = new Upload(UploadHandler.inMemory((metadata, bytes) ->
                uploadedEvidence.set(bytes, metadata.fileName())));
        upload.getElement().setAttribute("aria-label", "Unggah bukti kontribusi");
        upload.setAcceptedFileTypes("image/jpeg", "image/png", "image/webp");
        upload.setMaxFiles(1);
        upload.setDropLabel(new com.vaadin.flow.component.html.Span("Bukti opsional (JPEG, PNG, WebP)"));
        VerticalLayout form = new VerticalLayout(type, member, date, hours, amount, description, upload);
        Dialog dialog = new Dialog(form);
        dialog.setWidth("min(42rem, calc(100vw - 2rem))");
        type.addValueChangeListener(event -> showTypeFields(type, hours, amount));
        type.setValue(existing == null ? ContributionType.HOURS : existing.getType());
        member.setValue(existing == null ? null
                : members.stream().filter(item -> item.getId() == existing.getMemberId()).findFirst().orElse(null));
        if (existing != null) {
            date.setValue(existing.getDate());
            hours.setValue(existing.getHours() == null ? "" : existing.getHours().toPlainString());
            amount.setValue(existing.getAmount() == null ? "" : existing.getAmount().toPlainString());
            description.setValue(existing.getDescription() == null ? "" : existing.getDescription());
        }
        Button save = new Button(existing == null ? "Catat" : "Simpan perubahan", event -> {
            try {
                if (member.getValue() == null) {
                    ViewKit.error("Pilih anggota");
                    return;
                }
                byte[] evidence = uploadedEvidence.bytes();
                String contentType = null;
                if (evidence != null) {
                    contentType = inferContentType(uploadedEvidence.fileName());
                }
                ContributionUseCase.ContributionInput input = new ContributionUseCase.ContributionInput(
                        type.getValue(), date.getValue(), type.getValue() == ContributionType.HOURS
                        ? parseOptional(hours.getValue()) : null,
                        type.getValue() == ContributionType.HOURS ? null : parseOptional(amount.getValue()),
                        description.getValue(), evidence, contentType);
                if (existing == null) {
                    useCase.record(vaultId, actor, member.getValue().getId(), input);
                } else {
                    useCase.update(vaultId, existing.getId(), actor, member.getValue().getId(), input);
                }
                dialog.close();
                refresh();
                ViewKit.success(existing == null ? "Kontribusi berhasil dicatat" : "Kontribusi berhasil diperbarui");
            } catch (NumberFormatException exception) {
                ViewKit.error("Masukkan nilai angka yang valid");
            } catch (DomainException | IllegalArgumentException exception) {
                ViewKit.error(exception.getMessage());
            }
        });
        save.addClassName("kk-touch-button");
        Button cancel = new Button("Batal", event -> dialog.close());
        cancel.addClassName("kk-touch-button");
        form.add(new HorizontalLayout(save, cancel));
        dialog.open();
    }

    private void openReviewDialog(Contribution contribution, ReviewDecision decision) {
        ComboBox<VaultMember> reviewer = new ComboBox<>("Verifikator");
        reviewer.setItems(members.stream().filter(item -> item.getId() != contribution.getMemberId()).toList());
        reviewer.setItemLabelGenerator(VaultMember::getName);
        TextArea note = new TextArea("Catatan review");
        if (decision == ReviewDecision.REJECT) {
            note.setRequired(true);
            note.setRequiredIndicatorVisible(true);
        }
        Dialog dialog = new Dialog(new VerticalLayout(reviewer, note));
        Button save = new Button(decision == ReviewDecision.APPROVE ? "Setujui kontribusi" : "Tolak kontribusi",
                event -> submitReview(dialog, contribution, reviewer.getValue(), decision, note.getValue()));
        save.addClassName("kk-touch-button");
        Button cancel = new Button("Batal", event -> dialog.close());
        cancel.addClassName("kk-touch-button");
        dialog.add(new HorizontalLayout(save, cancel));
        dialog.open();
    }

    private void submitReview(Dialog dialog, Contribution contribution, VaultMember reviewer, ReviewDecision decision,
                              String note) {
        if (reviewer == null) {
            ViewKit.error("Pilih verifikator");
            return;
        }
        if (decision == ReviewDecision.REJECT && (note == null || note.isBlank())) {
            ViewKit.error("Catatan wajib diisi untuk menolak kontribusi");
            return;
        }
        try {
            useCase.review(vaultId, contribution.getId(), actor, reviewer.getId(), decision, note);
            dialog.close();
            refresh();
            showAudit(contribution);
            ViewKit.success(decision == ReviewDecision.APPROVE
                    ? "Kontribusi diverifikasi" : "Kontribusi ditolak");
        } catch (DomainException exception) {
            ViewKit.error(exception.getMessage());
        }
    }

    private void openAuditDialog(Contribution contribution) {
        Grid<ContributionReview> history = new Grid<>();
        configureReviewGrid(history);
        Paragraph error = new Paragraph();
        Paragraph empty = new Paragraph("Belum ada riwayat review.");
        try {
            List<ContributionReview> reviews = useCase.auditTrail(vaultId, contribution.getId(), actor);
            history.setItems(reviews);
            empty.setVisible(reviews.isEmpty());
        } catch (RuntimeException exception) {
            LOGGER.error("Gagal memuat jejak audit kontribusi {} pada kapsul {}",
                    contribution.getId(), vaultId, exception);
            history.setItems(List.of());
            empty.setVisible(false);
            ViewKit.error(error, "Jejak audit tidak dapat dimuat saat ini.");
        }
        Dialog dialog = new Dialog(new VerticalLayout(new H3("Jejak audit"), error, empty, history));
        dialog.setWidth("min(50rem, calc(100vw - 2rem))");
        dialog.open();
    }

    private void configureReviewGrid(Grid<ContributionReview> target) {
        target.addColumn(review -> memberNames.getOrDefault(review.getReviewerMemberId(), "Anggota"))
                .setHeader("Verifikator");
        target.addColumn(review -> review.getDecision() == ReviewDecision.APPROVE ? "Disetujui" : "Ditolak")
                .setHeader("Keputusan");
        target.addColumn(review -> review.getNote() == null ? "—" : review.getNote()).setHeader("Catatan");
        target.addColumn(review -> presenter.formatDateTime(review.getCreatedAt())).setHeader("Waktu");
        configureGridSize(target, "Jejak audit kontribusi");
    }

    private void delete(Contribution contribution) {
        try {
            useCase.delete(vaultId, contribution.getId(), actor);
            refresh();
            ViewKit.success("Kontribusi berhasil dihapus");
        } catch (DomainException exception) {
            ViewKit.error(exception.getMessage());
        }
    }

    private static void showTypeFields(Select<ContributionType> type, TextField hours, TextField amount) {
        boolean usesHours = type.getValue() == ContributionType.HOURS;
        hours.setVisible(usesHours);
        amount.setVisible(!usesHours);
    }

    private static BigDecimal parseOptional(String value) {
        return value == null || value.isBlank() ? null : new BigDecimal(value.strip());
    }

    private static String inferContentType(String filename) {
        String lower = filename.toLowerCase(java.util.Locale.ROOT);
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return "image/jpeg";
        }
        if (lower.endsWith(".png")) {
            return "image/png";
        }
        if (lower.endsWith(".webp")) {
            return "image/webp";
        }
        throw new IllegalArgumentException("Format bukti harus JPEG, PNG, atau WebP");
    }

    private static final class UploadedEvidence {
        private byte[] bytes;
        private String fileName;

        void set(byte[] bytes, String fileName) {
            this.bytes = bytes;
            this.fileName = fileName;
        }

        byte[] bytes() {
            return bytes;
        }

        String fileName() {
            return fileName;
        }
    }
}
