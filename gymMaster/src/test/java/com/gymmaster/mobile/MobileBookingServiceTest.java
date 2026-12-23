package com.gymmaster.mobile;

import com.gymmaster.exception.BusinessException;
import com.gymmaster.service.*;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MobileBookingServiceTest {
    private final JdbcTemplate jdbc = mock(JdbcTemplate.class);
    private final VenueService venues = mock(VenueService.class);
    private final AccountService accounts = mock(AccountService.class);
    private final MobileBookingService service = new MobileBookingService(jdbc, venues, mock(FacilityService.class),
            accounts, mock(CustomerService.class), mock(ReservationService.class), mock(BillService.class),
            java.time.Clock.systemUTC());

    @Test void pricesAreCalculatedOnServer() {
        assertEquals(new BigDecimal("30.00"), MobileBookingService.price(100, "gold member"));
        assertEquals(new BigDecimal("60.00"), MobileBookingService.price(100, "silver member"));
        assertEquals(new BigDecimal("80.00"), MobileBookingService.price(100, "copper member"));
        assertEquals(new BigDecimal("100.00"), MobileBookingService.price(100, null));
        assertThrows(BusinessException.class, () -> MobileBookingService.price(-1, null));
    }

    @Test void rejectsExpiredSlotsBeforeQuoting() {
        assertThrows(BusinessException.class, () -> service.quote(1, 1, LocalDate.now(ZoneId.of("Asia/Shanghai")).minusDays(1), 1));
        assertThrows(BusinessException.class, () -> service.quote(1, 1, LocalDate.now(ZoneId.of("Asia/Shanghai")), 0));
        verifyNoInteractions(venues);
    }

    @Test void shanghaiSlotBoundaryUsesOneClock() {
        var clock = java.time.Clock.fixed(java.time.Instant.parse("2026-12-23T01:00:00Z"), ZoneId.of("UTC"));
        var timed = new MobileBookingService(jdbc, venues, mock(FacilityService.class), accounts,
                mock(CustomerService.class), mock(ReservationService.class), mock(BillService.class), clock);
        assertEquals("SLOT_EXPIRED", assertThrows(BusinessException.class,
                () -> timed.quote(1, 1, LocalDate.of(2026, 12, 23), 1)).getErrorCode());
        assertThrows(BusinessException.class, () -> timed.quote(1, 1, LocalDate.of(2026, 12, 30), 1));
        verifyNoInteractions(venues);
    }

    @Test void returnsOriginalReceiptForRepeatedRequest() {
        UUID id = UUID.randomUUID();
        LocalDate date = LocalDate.now(ZoneId.of("Asia/Shanghai")).plusDays(1);
        String payload = "1|" + date + "|2|3|10";
        when(jdbc.queryForMap(anyString(), eq(4), eq(id.toString()))).thenReturn(Map.of(
                "payload", payload, "reservation_id", 7, "bill_id", 8, "amount", new BigDecimal("10.00")));
        var receipt = service.book(4, id, 1, date, 2, 3, new BigDecimal("10.00"));
        assertEquals(7, receipt.reservationId());
        assertEquals(8, receipt.billId());
        verifyNoInteractions(venues, accounts);
    }

    @Test void rejectsReusingRequestForDifferentPayload() {
        UUID id = UUID.randomUUID();
        when(jdbc.queryForMap(anyString(), eq(4), eq(id.toString()))).thenReturn(Map.of("payload", "different"));
        assertThrows(BusinessException.class, () -> service.book(4, id, 1,
                LocalDate.now(ZoneId.of("Asia/Shanghai")).plusDays(1), 2, 3, BigDecimal.TEN));
        verifyNoInteractions(venues, accounts);
    }

    @Test void rejectsAnAccountNotOwnedByTheCustomer() {
        UUID id = UUID.randomUUID();
        LocalDate date = LocalDate.now(ZoneId.of("Asia/Shanghai")).plusDays(1);
        var previous = new java.util.HashMap<String, Object>();
        previous.put("payload", "1|" + date + "|2|3|10");
        when(jdbc.queryForMap(anyString(), eq(4), eq(id.toString()))).thenReturn(previous);
        when(jdbc.queryForList(contains("FROM venue"), eq(Integer.class), eq(1))).thenReturn(List.of(1));
        assertThrows(BusinessException.class, () -> service.book(4, id, 1, date, 2, 3, BigDecimal.TEN));
        verifyNoInteractions(accounts);
    }
}
