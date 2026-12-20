package com.gymmaster.mobile;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

import com.gymmaster.entity.Account;
import com.gymmaster.entity.Bill;
import com.gymmaster.entity.Customer;
import com.gymmaster.entity.Facility;
import com.gymmaster.entity.Reservation;
import com.gymmaster.entity.Venue;
import com.gymmaster.exception.BusinessException;
import com.gymmaster.service.AccountService;
import com.gymmaster.service.BillService;
import com.gymmaster.service.CustomerService;
import com.gymmaster.service.FacilityService;
import com.gymmaster.service.ReservationService;
import com.gymmaster.service.VenueService;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class MobileBookingService {
    private static final ZoneId ZONE = ZoneId.of("Asia/Shanghai");
    private static final List<LocalTime> SLOTS = List.of(LocalTime.of(9, 0), LocalTime.of(10, 0),
            LocalTime.of(11, 0), LocalTime.of(15, 0), LocalTime.of(16, 0), LocalTime.of(17, 0),
            LocalTime.of(18, 0), LocalTime.of(19, 0));

    private final JdbcTemplate jdbc;
    private final VenueService venues;
    private final FacilityService facilities;
    private final AccountService accounts;
    private final CustomerService customers;
    private final ReservationService reservations;
    private final BillService bills;

    public record Quote(UUID requestId, BigDecimal amount, String venueName) {}
    public record Receipt(int reservationId, int billId, BigDecimal amount) {}

    static BigDecimal price(int venuePrice, String membership) {
        if (venuePrice < 0) throw new BusinessException("Invalid venue price.");
        BigDecimal rate = switch (membership == null ? "" : membership) {
            case "copper member" -> new BigDecimal("0.8");
            case "silver member" -> new BigDecimal("0.6");
            case "gold member" -> new BigDecimal("0.3");
            default -> BigDecimal.ONE;
        };
        return BigDecimal.valueOf(venuePrice).multiply(rate).setScale(2, RoundingMode.HALF_UP);
    }

    private void validateDate(LocalDate date, int period) {
        LocalDate today = LocalDate.now(ZONE);
        if (date == null || period < 1 || period > SLOTS.size() || date.isBefore(today)
                || !date.isBefore(today.plusDays(7))
                || (date.equals(today) && !java.time.LocalTime.now(ZONE).isBefore(SLOTS.get(period - 1)))) {
            throw new BusinessException("Invalid or expired time slot.");
        }
    }

    private Venue venue(int id) {
        Venue venue = venues.getById(id);
        if (venue == null || !"available".equals(venue.getStatus())) throw new BusinessException("Venue unavailable.");
        return venue;
    }

    private BigDecimal total(int uid, Venue venue) {
        Customer customer = customers.getById(uid);
        if (customer == null) throw new BusinessException("Customer not found.");
        return price(venue.getPrice(), customer.getMembership());
    }

    public Quote quote(int uid, int venueId, LocalDate date, int period) {
        validateDate(date, period);
        Venue venue = venue(venueId);
        return new Quote(UUID.randomUUID(), total(uid, venue), venue.getVname());
    }

    @Transactional
    public Receipt book(int uid, UUID requestId, int venueId, LocalDate date, int period,
            int accountId, BigDecimal expectedAmount) {
        if (requestId == null || date == null || expectedAmount == null) throw new BusinessException("Invalid booking.");
        String payload = venueId + "|" + date + "|" + period + "|" + accountId + "|" + expectedAmount.stripTrailingZeros().toPlainString();
        jdbc.update("INSERT INTO mobile_booking_request (uid,request_id,payload) VALUES (?,?,?) " +
                "ON DUPLICATE KEY UPDATE request_id=request_id", uid, requestId.toString(), payload);
        var previous = jdbc.queryForMap("SELECT payload,reservation_id,bill_id,amount FROM mobile_booking_request " +
                "WHERE uid=? AND request_id=? FOR UPDATE", uid, requestId.toString());
        if (!payload.equals(previous.get("payload"))) throw new BusinessException("Request ID already used.");
        if (previous.get("reservation_id") != null) {
            return new Receipt(((Number) previous.get("reservation_id")).intValue(),
                    ((Number) previous.get("bill_id")).intValue(), (BigDecimal) previous.get("amount"));
        }
        validateDate(date, period);
        if (jdbc.queryForList("SELECT vid FROM venue WHERE vid=? FOR UPDATE", Integer.class, venueId).isEmpty())
            throw new BusinessException("Venue unavailable.");
        if (jdbc.queryForList("SELECT aid FROM account WHERE aid=? AND uid=? AND is_active=1 FOR UPDATE",
                Integer.class, accountId, uid).isEmpty()) throw new BusinessException("Account unavailable.");
        Venue venue = venue(venueId);
        Facility facility = facilities.getById(venue.getFid());
        Account account = accounts.getById(accountId);
        if (facility == null || account == null || account.getBalance() == null) throw new BusinessException("Booking unavailable.");
        BigDecimal charge = total(uid, venue);
        if (charge.compareTo(expectedAmount) != 0) throw new BusinessException("Price changed. Request a new quote.");
        if (account.getBalance().compareTo(charge) < 0) throw new BusinessException("Insufficient balance.");
        java.sql.Date sqlDate = java.sql.Date.valueOf(date);
        int[] remaining = venues.remainingCapacity(venue, sqlDate);
        if (remaining[period - 1] < 1) throw new BusinessException("Time slot is full.");

        Reservation reservation = new Reservation();
        reservation.setRuid(uid);
        reservation.setRdate(sqlDate);
        reservation.setFacility(venue.getFid());
        reservation.setVenue(venueId);
        reservation.setPeriod(String.valueOf(period));
        reservation.setAmount(1);
        reservation.setStatus("valid");
        reservation.setPayment("account");
        reservations.save(reservation);

        account.setBalance(account.getBalance().subtract(charge));
        account.setLastUpdate(new java.util.Date());
        accounts.updateById(account);
        Bill bill = new Bill();
        bill.setUid(uid);
        bill.setBrid(reservation.getRid());
        bill.setFigure(charge);
        bill.setFname(facility.getFname());
        bill.setVname(venue.getVname());
        bill.setBdate(new Timestamp(System.currentTimeMillis()));
        bill.setOperator("system");
        bills.save(bill);
        jdbc.update("UPDATE mobile_booking_request SET reservation_id=?,bill_id=?,amount=? WHERE uid=? AND request_id=?",
                reservation.getRid(), bill.getBid(), charge, uid, requestId.toString());
        return new Receipt(reservation.getRid(), bill.getBid(), charge);
    }
}
