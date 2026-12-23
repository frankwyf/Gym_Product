package com.gymmaster.operations;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.gymmaster.common.BackMsg;
import com.gymmaster.controller.UntilController;
import com.gymmaster.controller.VenueController;
import com.gymmaster.controller.ReservationController;
import com.gymmaster.entity.Course;
import com.gymmaster.entity.Venue;
import com.gymmaster.exception.BusinessException;
import com.gymmaster.mobile.MobileBookingService;
import com.gymmaster.service.CoachService;
import com.gymmaster.service.CourseService;
import com.gymmaster.service.FacilityService;
import com.gymmaster.service.VenueService;
import javax.validation.Valid;
import javax.validation.constraints.Min;
import javax.validation.constraints.NotNull;
import javax.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * Admin-only operations. Permissions ending in :all explicitly grant access to
 * every venue. Scoped permissions are denied until a venue assignment exists.
 * Financial and capacity mutations remain disabled until the shared writer is ready.
 */
@RestController
@RequestMapping("/ops/v1")
@RequiredArgsConstructor
public class OperationsController {
    private final VenueController venues;
    private final UntilController catalog;
    private final ReservationController reservations;
    private final VenueService venueService;
    private final CourseService courses;
    private final CoachService coaches;
    private final FacilityService facilities;
    private final MobileBookingService bookings;

    @GetMapping("/venue/getAvailableVenues")
    @PreAuthorize("hasAnyAuthority('gym:venue:read:all','*:*:*')")
    public Object venues() { return venues.getAvailableVenues(); }

    @GetMapping("/venue/getById")
    @PreAuthorize("hasAnyAuthority('gym:venue:read:all','*:*:*')")
    public Object venue(@RequestParam int vid) { return venues.getById(vid); }

    @GetMapping("/venue/getByName")
    @PreAuthorize("hasAnyAuthority('gym:venue:read:all','*:*:*')")
    public Object venueName(@RequestParam String vname) { return venues.getByName(vname); }

    @GetMapping("/venue/getFid")
    @PreAuthorize("hasAnyAuthority('gym:venue:read:all','*:*:*')")
    public Object venueFacility(@RequestParam int fids) { return venues.getFid(fids); }

    @GetMapping("/venue/getDate")
    @PreAuthorize("hasAnyAuthority('gym:venue:read:all','*:*:*')")
    public Object venueDate(@RequestParam String date) { return venues.getDate(date); }

    public record VenueEdit(@NotNull Integer vid, @NotNull @Min(0) Integer price, @Size(max=255) String description) {}

    @PutMapping("/venue/edit")
    @PreAuthorize("hasAnyAuthority('gym:venue:edit:all','*:*:*')")
    public Object editVenue(@Valid @RequestBody VenueEdit body) {
        if (venueService.getById(body.vid()) == null) throw new BusinessException("Venue not found.");
        boolean updated = venueService.update(new LambdaUpdateWrapper<Venue>()
                .eq(Venue::getVid, body.vid()).set(Venue::getPrice, body.price())
                .set(Venue::getDescription, body.description()));
        if (!updated) throw new BusinessException("Venue could not be updated.");
        return BackMsg.success("Venue updated.");
    }

    @GetMapping("/until/allCourses")
    @PreAuthorize("hasAnyAuthority('gym:course:read:all','*:*:*')")
    public Object courses() { return catalog.DisplayCourses(); }

    @GetMapping("/until/coaches")
    @PreAuthorize("hasAnyAuthority('gym:course:read:all','*:*:*')")
    public Object coaches() { return catalog.DisplayCoaches(); }

    @GetMapping("/until/Course/coaid")
    @PreAuthorize("hasAnyAuthority('gym:course:read:all','*:*:*')")
    public Object courseCoach(@RequestParam int coAid) { return catalog.searchCourseByCoaid(coAid); }

    @GetMapping("/until/Course/Type")
    @PreAuthorize("hasAnyAuthority('gym:course:read:all','*:*:*')")
    public Object courseType(@RequestParam String courseType) { return catalog.searchCourseByType(courseType); }

    @GetMapping("/until/Course/VenueCourse")
    @PreAuthorize("hasAnyAuthority('gym:course:read:all','*:*:*')")
    public Object courseVenue(@RequestParam int courseVenue) { return catalog.searchCourseByVenue(courseVenue); }

    @GetMapping("/until/Course/Price")
    @PreAuthorize("hasAnyAuthority('gym:course:read:all','*:*:*')")
    public Object coursePrice(@RequestParam int max, @RequestParam int min) { return catalog.searchCourseByPrice(max, min); }

    public record CourseEdit(@NotNull Integer couid, @NotNull @Min(0) Integer price,
            @Size(max=50) String type, @Min(1) int capability, @Size(max=500) String description) {}

    @PutMapping("/until/updateCourse")
    @PreAuthorize("hasAnyAuthority('gym:course:edit:all','*:*:*')")
    public Object editCourse(@Valid @RequestBody CourseEdit body) {
        if (body.type() == null || body.type().isBlank()) throw new BusinessException("Course type is required.");
        boolean updated = courses.update(new LambdaUpdateWrapper<Course>().eq(Course::getCouid, body.couid())
                .set(Course::getPrice, body.price()).set(Course::getType, body.type())
                .set(Course::getCapability, body.capability()).set(Course::getDescription, body.description()));
        if (!updated) throw new BusinessException("Course not found.");
        return BackMsg.success("Course updated.");
    }

    @PostMapping("/until/addCourse")
    @PreAuthorize("hasAnyAuthority('gym:course:edit:all','*:*:*')")
    public Object addCourse(@Valid @RequestBody CourseCreate body) {
        Course input = new Course();
        input.setCoaid(body.coaid());
        input.setPrice(body.price());
        input.setType(body.type());
        input.setCover(body.cover());
        input.setDescription(body.description());
        input.setCourseFacility(body.courseFacility());
        input.setCourseVenue(body.courseVenue());
        input.setCapability(body.capability());
        input.setTime(body.time());
        if (coaches.getById(input.getCoaid()) == null || facilities.getById(input.getCourseFacility()) == null
                || venueService.getOne(new LambdaQueryWrapper<Venue>().eq(Venue::getVid, input.getCourseVenue())
                    .eq(Venue::getFid, input.getCourseFacility())) == null) {
            throw new BusinessException("Invalid course references.");
        }
        input.setCouid(null);
        if (!courses.save(input)) throw new BusinessException("Course could not be created.");
        return BackMsg.success(input.getCouid());
    }

    public record CourseCreate(@Min(1) int coaid, @NotNull @Min(0) Integer price,
            @javax.validation.constraints.NotBlank @Size(max=50) String type, String cover,
            @Size(max=500) String description, @Min(1) int courseFacility,
            @Min(1) int courseVenue, @Min(1) int capability, java.sql.Timestamp time) {}

    @DeleteMapping("/until/Course/Delete/{id}")
    @PreAuthorize("hasAnyAuthority('gym:course:edit:all','*:*:*')")
    public Object deleteCourse(@PathVariable int id) {
        if (!courses.removeById(id)) throw new BusinessException("Course not found.");
        return BackMsg.success("Course deleted.");
    }

    @GetMapping("/reservation/page")
    @PreAuthorize("hasAnyAuthority('gym:reservation:read:all','*:*:*')")
    public Object reservationPage(@RequestParam(defaultValue="1") int page,
            @RequestParam(defaultValue="10") int pageSize) {
        if (page < 1 || pageSize < 1 || pageSize > 100) throw new BusinessException("Invalid page.");
        return reservations.page(page, pageSize);
    }

    @GetMapping("/reservation/findId")
    @PreAuthorize("hasAnyAuthority('gym:reservation:read:all','*:*:*')")
    public Object reservation(@RequestParam int id) { return reservations.findById(id); }

    @GetMapping("/reservation/findVid")
    @PreAuthorize("hasAnyAuthority('gym:reservation:read:all','*:*:*')")
    public Object venueReservations(@RequestParam int id) { return reservations.findByVenueId(id); }

    public record BlockRequest(@NotNull @Min(1) Integer venueId, @NotNull java.time.LocalDate date,
            @NotNull @Min(1) @javax.validation.constraints.Max(8) Integer period) {}

    @PostMapping("/reservation/block")
    @PreAuthorize("hasAnyAuthority('gym:reservation:edit:all','*:*:*')")
    public Object block(@Valid @RequestBody BlockRequest body) {
        return BackMsg.success(bookings.block(body.venueId(), body.date(), body.period()));
    }

    @PutMapping("/reservation/unblock")
    @PreAuthorize("hasAnyAuthority('gym:reservation:edit:all','*:*:*')")
    public Object unblock(@RequestParam int venueId, @RequestParam int blockId) {
        bookings.unblock(venueId, blockId);
        return BackMsg.success("Slot unblocked.");
    }
}
