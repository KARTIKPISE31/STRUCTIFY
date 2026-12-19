package com.structify.controller;

import com.structify.model.Appointment;
import com.structify.model.Builder;
import com.structify.model.User;
import com.structify.repository.UserRepository;
import com.structify.service.AppointmentService;
import com.structify.service.BuilderService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import java.security.Principal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Controller
public class AppointmentController {

    @Autowired
    private AppointmentService appointmentService;

    @Autowired
    private BuilderService builderService;

    @Autowired
    private UserRepository userRepository;

    // ==========================================
    // CLIENT USER PATHWAYS
    // ==========================================

    @GetMapping("/user/appointments")
    public String clientAppointments(Principal principal, Model model) {
        if (principal == null) {
            return "redirect:/login";
        }
        User user = userRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new IllegalStateException("User not found"));

        List<Appointment> appointments = appointmentService.getClientAppointments(user.getId());
        model.addAttribute("appointments", appointments);
        return "user/appointments";
    }

    @GetMapping("/user/appointments/book")
    public String bookAppointmentForm(@RequestParam("builderId") UUID builderId, Principal principal, Model model) {
        if (principal == null) {
            return "redirect:/login";
        }
        Optional<Builder> builderOpt = builderService.getBuilderById(builderId);
        if (builderOpt.isEmpty() || !"APPROVED".equals(builderOpt.get().getVerificationStatus())) {
            return "redirect:/user/builders";
        }
        model.addAttribute("builder", builderOpt.get());
        return "user/book-appointment";
    }

    @PostMapping("/user/appointments/book")
    public String processBooking(
            @RequestParam("builderId") UUID builderId,
            @RequestParam("appointmentDate") String dateStr,
            @RequestParam("appointmentTime") String timeStr,
            @RequestParam(value = "notes", required = false) String notes,
            Principal principal,
            Model model
    ) {
        if (principal == null) {
            return "redirect:/login";
        }
        User user = userRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new IllegalStateException("User not found"));

        Optional<Builder> builderOpt = builderService.getBuilderById(builderId);
        if (builderOpt.isEmpty()) {
            return "redirect:/user/builders";
        }

        try {
            LocalDate date = LocalDate.parse(dateStr);
            LocalTime time = LocalTime.parse(timeStr);
            appointmentService.bookAppointment(user, builderOpt.get(), date, time, notes);
        } catch (Exception e) {
            model.addAttribute("builder", builderOpt.get());
            model.addAttribute("errorMsg", e.getMessage() != null ? e.getMessage() : "Invalid input parameters.");
            return "user/book-appointment";
        }

        return "redirect:/user/appointments";
    }

    @PostMapping("/user/appointments/{id}/accept-reschedule")
    public String acceptReschedule(@PathVariable("id") UUID id, Principal principal) {
        if (principal == null) {
            return "redirect:/login";
        }
        User user = userRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new IllegalStateException("User not found"));

        Appointment app = appointmentService.getAppointmentById(id)
                .orElseThrow(() -> new IllegalArgumentException("Appointment not found"));

        // Ensure client owns the appointment
        if (!app.getUser().getId().equals(user.getId())) {
            return "redirect:/user/appointments";
        }

        try {
            appointmentService.updateAppointmentStatus(id, "ACCEPTED");
        } catch (Exception e) {
            return "redirect:/user/appointments?error=" + java.net.URLEncoder.encode(e.getMessage() != null ? e.getMessage() : "Unable to update", java.nio.charset.StandardCharsets.UTF_8);
        }
        return "redirect:/user/appointments?success=reschedule_accepted";
    }

    @PostMapping("/user/appointments/{id}/cancel")
    public String cancelAppointment(@PathVariable("id") UUID id, Principal principal) {
        if (principal == null) {
            return "redirect:/login";
        }
        User user = userRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new IllegalStateException("User not found"));

        try {
            appointmentService.cancelAppointmentByClient(id, user);
        } catch (Exception e) {
            return "redirect:/user/appointments?error=" + java.net.URLEncoder.encode(e.getMessage() != null ? e.getMessage() : "Unable to cancel", java.nio.charset.StandardCharsets.UTF_8);
        }
        return "redirect:/user/appointments?success=cancelled";
    }

    // ==========================================
    // BUILDER CONTRACTOR PATHWAYS
    // ==========================================

    @GetMapping("/builder/appointments")
    public String builderAppointments(Principal principal, Model model) {
        if (principal == null) {
            return "redirect:/login";
        }
        User user = userRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new IllegalStateException("User not found"));
        Builder builder = builderService.findByUserId(user.getId())
                .orElseThrow(() -> new IllegalStateException("Builder profile not found"));

        if (!"APPROVED".equals(builder.getVerificationStatus())) {
            return "redirect:/builder/verify";
        }

        List<Appointment> appointments = appointmentService.getBuilderAppointments(builder.getId());
        model.addAttribute("appointments", appointments);
        model.addAttribute("builder", builder);
        return "builder/appointments";
    }

    @PostMapping("/builder/appointments/{id}/status")
    public String updateStatus(
            @PathVariable("id") UUID id,
            @RequestParam("status") String status,
            Principal principal
    ) {
        if (principal == null) {
            return "redirect:/login";
        }
        User user = userRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new IllegalStateException("User not found"));
        Builder builder = builderService.findByUserId(user.getId())
                .orElseThrow(() -> new IllegalStateException("Builder profile not found"));

        Appointment app = appointmentService.getAppointmentById(id)
                .orElseThrow(() -> new IllegalArgumentException("Appointment not found"));

        // Ensure builder owns the appointment
        if (!app.getBuilder().getId().equals(builder.getId())) {
            return "redirect:/builder/appointments";
        }

        try {
            appointmentService.updateAppointmentStatus(id, status);
        } catch (Exception e) {
            return "redirect:/builder/appointments?error=true";
        }
        return "redirect:/builder/appointments";
    }

    @PostMapping("/builder/appointments/{id}/reschedule")
    public String reschedule(
            @PathVariable("id") UUID id,
            @RequestParam("appointmentDate") String dateStr,
            @RequestParam("appointmentTime") String timeStr,
            Principal principal
    ) {
        if (principal == null) {
            return "redirect:/login";
        }
        User user = userRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new IllegalStateException("User not found"));
        Builder builder = builderService.findByUserId(user.getId())
                .orElseThrow(() -> new IllegalStateException("Builder profile not found"));

        Appointment app = appointmentService.getAppointmentById(id)
                .orElseThrow(() -> new IllegalArgumentException("Appointment not found"));

        // Ensure builder owns the appointment
        if (!app.getBuilder().getId().equals(builder.getId())) {
            return "redirect:/builder/appointments";
        }

        try {
            LocalDate date = LocalDate.parse(dateStr);
            LocalTime time = LocalTime.parse(timeStr);
            appointmentService.rescheduleAppointment(id, date, time);
        } catch (Exception e) {
            return "redirect:/builder/appointments?error=true";
        }

        return "redirect:/builder/appointments";
    }
}
