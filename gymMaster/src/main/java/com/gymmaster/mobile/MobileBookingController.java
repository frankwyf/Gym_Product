package com.gymmaster.mobile;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;
import javax.servlet.http.HttpServletRequest;
import javax.validation.Valid;
import javax.validation.constraints.*;

import com.gymmaster.common.BackMsg;
import com.gymmaster.common.CurrentUserResolver;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/mobile/v1/bookings")
@RequiredArgsConstructor
public class MobileBookingController {
    private final MobileBookingService bookings;
    private final CurrentUserResolver currentUser;

    public record QuoteRequest(@Positive int venueId, @NotNull LocalDate date, @Min(1) @Max(8) int period) {}
    public record BookingRequest(@NotNull UUID requestId, @Positive int venueId, @NotNull LocalDate date,
            @Min(1) @Max(8) int period, @Positive int accountId, @NotNull @DecimalMin("0.00") @Digits(integer = 7, fraction = 2) BigDecimal expectedAmount) {}

    @PostMapping("/quote")
    public BackMsg<MobileBookingService.Quote> quote(@Valid @RequestBody QuoteRequest body, HttpServletRequest request) {
        return BackMsg.success(bookings.quote(currentUser.getUserId(request), body.venueId(), body.date(), body.period()));
    }

    @PostMapping
    public BackMsg<MobileBookingService.Receipt> book(@Valid @RequestBody BookingRequest body, HttpServletRequest request) {
        return BackMsg.success(bookings.book(currentUser.getUserId(request), body.requestId(), body.venueId(),
                body.date(), body.period(), body.accountId(), body.expectedAmount()));
    }
}
