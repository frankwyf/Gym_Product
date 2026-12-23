package com.gymmaster.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class BookingClockConfig {
    @Bean
    public Clock bookingClock() { return Clock.systemUTC(); }
}
