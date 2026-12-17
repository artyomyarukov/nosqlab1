package com.yarukov.nosql.service;

import com.yarukov.nosql.dao.cassandra.TechnicalEventDao;
import com.yarukov.nosql.dao.couchdb.CouchDbReadDao.Source;
import com.yarukov.nosql.dao.couchdb.TicketCrudDao;
import com.yarukov.nosql.dao.couchdb.TicketQueryDao;
import com.yarukov.nosql.dao.couchdb.UserCouchDao;
import com.yarukov.nosql.dto.CreateTicketRequest;
import com.yarukov.nosql.dto.TicketAnalyticsResponse;
import com.yarukov.nosql.model.cassandra.TechnicalEvent;
import com.yarukov.nosql.model.couchdb.TicketConflictException;
import com.yarukov.nosql.model.couchdb.TicketDoc;
import com.yarukov.nosql.model.couchdb.UserDoc;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class TicketService {

    private final TicketCrudDao ticketCrudDao;
    private final TicketQueryDao ticketQueryDao;
    private final UserCouchDao userCouchDao;
    private final AuthService authService;
    private final TechnicalEventDao technicalEventDao;

    private static final Set<String> STATUSES = Set.of("NEW", "IN_PROGRESS", "RESOLVED", "CLOSED");
    private static final String OBJECT_TYPE = "TICKET";


    public TicketDoc createTicket(CreateTicketRequest request, String token) {
        authService.getActiveSessionOrThrow(token);

        if (request.userId() == null || request.userId().isBlank()) {
            throw new RuntimeException("У обращения должен быть указан пользователь");
        }
        userCouchDao.findById(request.userId(), Source.PRIMARY)
                .orElseThrow(() -> new RuntimeException("Пользователь обращения не найден в CouchDB"));

        TicketDoc ticket = TicketDoc.builder()
                .id("ticket_" + UUID.randomUUID())
                .userId(request.userId())
                .title(request.title())
                .description(request.description())
                .tags(request.tags() == null ? List.of() : request.tags())
                .attachments(request.attachments() == null ? List.of() : request.attachments())
                .status("NEW")
                .changeCount(1)
                .createdAt(Instant.now())
                .build();

        return ticketCrudDao.save(ticket);
    }

    public TicketDoc updateTicketStatus(String ticketId, String newStatus, String token, String expectedRev) {
        authService.getActiveSessionOrThrow(token);

        if (newStatus == null || !STATUSES.contains(newStatus)) {
            throw new RuntimeException("Недопустимый статус обращения");
        }

        TicketDoc ticket = ticketCrudDao.findById(ticketId, Source.PRIMARY)
                .orElseThrow(() -> new RuntimeException("Тикет не найден"));

        if (expectedRev != null && !expectedRev.equals(ticket.getRev())) {
            throw new TicketConflictException();
        }
        if (newStatus.equals(ticket.getStatus())) {
            return ticket;
        }
        String previousStatus = ticket.getStatus();
        ticket.setStatus(newStatus);
        ticket.setChangeCount(ticket.getChangeCount() + 1);

        TicketDoc saved = ticketCrudDao.save(ticket);
        Instant occurredAt = Instant.now();
        LocalDate date = occurredAt.atOffset(ZoneOffset.UTC).toLocalDate();
        TechnicalEvent event = new TechnicalEvent(OBJECT_TYPE, ticketId, startOfWeek(date), occurredAt,
                UUID.randomUUID(), "TICKET_STATUS_UPDATED", "INFO", "Статус: " + previousStatus + " -> " + newStatus);
        try {
            technicalEventDao.save(event);
        } catch (DataAccessException error) {
            log.warn("Не удалось записать событие смены статуса обращения {} в Cassandra", ticketId, error);
        }
        return saved;
    }

    public List<TechnicalEvent> getLatestEvents(String ticketId, LocalDate date, int limit) {
        return technicalEventDao.findLatest(OBJECT_TYPE, ticketId, startOfWeek(date), limit);
    }

    private static LocalDate startOfWeek(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    public List<TicketDoc> getAllTickets() {
        return ticketCrudDao.findAll();
    }

    public Optional<TicketDoc> getTicket(String id, boolean fresh) {
        return ticketCrudDao.findById(id, fresh ? Source.PRIMARY : Source.REPLICAS);
    }

    public List<TicketDoc> findByTags(String tag, String fromDate, int limit, int skip) {
        return ticketQueryDao.findByTagsAndDate(tag, fromDate, limit, skip);
    }


    public JsonNode explainSearch(String tag, String fromDate) {
        return ticketQueryDao.explainFindByTagsAndDate(tag, fromDate);
    }

    public TicketAnalyticsResponse getAnalytics() {
        return ticketQueryDao.getAverageChangesByStatus();
    }



    public String runMigration(String token) {
        authService.getActiveSessionOrThrow(token);

        List<TicketDoc> allTickets = ticketCrudDao.findAll(Source.PRIMARY);
        int migratedCount = 0;

        for (TicketDoc ticket : allTickets) {
            if (ticket.getEmbeddedUser() != null && ticket.getUserId() == null) {
                UserDoc embedded = ticket.getEmbeddedUser();
                if (embedded.getId() == null || embedded.getId().isBlank()) {
                    throw new RuntimeException("У вложенного пользователя отсутствует ID");
                }
                if (userCouchDao.findById(embedded.getId(), Source.PRIMARY).isEmpty()) {
                    UserDoc user = UserDoc.builder()
                            .id(embedded.getId())
                            .username(embedded.getUsername())
                            .fullName(embedded.getFullName())
                            .phone(embedded.getPhone())
                            .deliveryAddress(embedded.getDeliveryAddress())
                            .role(embedded.getRole())
                            .createdAt(embedded.getCreatedAt())
                            .build();
                    userCouchDao.save(user);
                }
                ticket.setUserId(embedded.getId());
                ticket.setEmbeddedUser(null);
                ticketCrudDao.save(ticket);
                migratedCount++;
            }
        }



        return "Миграция завершена, обновлено документов: " + migratedCount;
    }
    public List<TicketDoc> findByAttachmentType(String contentType) {
        return ticketQueryDao.findByAttachmentType(contentType);
    }
}
