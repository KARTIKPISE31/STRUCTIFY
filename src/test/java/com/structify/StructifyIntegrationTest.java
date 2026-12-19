package com.structify;

import com.structify.model.*;
import com.structify.repository.AIEstimationRepository;
import com.structify.repository.BuilderRepository;
import com.structify.repository.DirectMessageRepository;
import com.structify.repository.PasswordResetTokenRepository;
import com.structify.repository.UserRepository;
import com.structify.service.AppointmentService;
import com.structify.service.DirectMessageService;
import com.structify.service.FileStorageService;
import com.structify.service.GeminiService;
import com.structify.service.PasswordResetService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class StructifyIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private BuilderRepository builderRepository;

    @Autowired
    private AIEstimationRepository aiEstimationRepository;

    @Autowired
    private PasswordResetService passwordResetService;

    @Autowired
    private PasswordResetTokenRepository tokenRepository;

    @Autowired
    private AppointmentService appointmentService;

    @Autowired
    private DirectMessageService directMessageService;

    @Autowired
    private DirectMessageRepository directMessageRepository;

    @Autowired
    private FileStorageService fileStorageService;

    @Autowired
    private GeminiService geminiService;

    @Test
    void publicPagesAndHealthCheckWork() throws Exception {
        mockMvc.perform(get("/")).andExpect(status().isOk());
        mockMvc.perform(get("/login")).andExpect(status().isOk());
        mockMvc.perform(get("/register")).andExpect(status().isOk());
        mockMvc.perform(get("/register/user")).andExpect(status().isOk());
        mockMvc.perform(get("/register/builder")).andExpect(status().isOk());
        mockMvc.perform(get("/forgot-password")).andExpect(status().isOk());
        mockMvc.perform(get("/health")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void diagnosticEndpointsRequireAdmin() throws Exception {
        mockMvc.perform(get("/db-check")).andExpect(status().is3xxRedirection());
    }

    @Test
    @WithMockUser(username = "psvisnu15@gmail.com", roles = {"USER"})
    void clientPagesRenderWithoutErrors() throws Exception {
        mockMvc.perform(get("/user/dashboard")).andExpect(status().isOk());
        mockMvc.perform(get("/user/builders")).andExpect(status().isOk());
        mockMvc.perform(get("/user/appointments")).andExpect(status().isOk());
        mockMvc.perform(get("/user/estimator")).andExpect(status().isOk());
        mockMvc.perform(get("/user/estimator/history")).andExpect(status().isOk());
        mockMvc.perform(get("/user/chat")).andExpect(status().isOk());
        mockMvc.perform(get("/profile")).andExpect(status().isOk());
        mockMvc.perform(get("/messages")).andExpect(status().isOk());
        mockMvc.perform(get("/notifications")).andExpect(status().isOk());

        Builder builder = builderRepository.findByVerificationStatus("APPROVED").get(0);
        mockMvc.perform(get("/user/builders/" + builder.getId())).andExpect(status().isOk());
        mockMvc.perform(get("/messages/" + builder.getUser().getId())).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "apex.constructions@structify.com", roles = {"BUILDER"})
    void builderPagesRenderWithoutErrors() throws Exception {
        mockMvc.perform(get("/builder/dashboard"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("projectCount", "profileCompleteness"));
        mockMvc.perform(get("/builder/profile")).andExpect(status().isOk());
        mockMvc.perform(get("/builder/portfolio")).andExpect(status().isOk());
        mockMvc.perform(get("/builder/portfolio/new")).andExpect(status().isOk());
        mockMvc.perform(get("/builder/appointments")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "pskartik31@gmail.com", roles = {"ADMIN"})
    void adminPagesAndDbCheckWork() throws Exception {
        mockMvc.perform(get("/admin/dashboard")).andExpect(status().isOk());
        mockMvc.perform(get("/admin/verify-queue")).andExpect(status().isOk());
        mockMvc.perform(get("/admin/users")).andExpect(status().isOk());
        mockMvc.perform(get("/db-check")).andExpect(status().isOk()).andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    @WithMockUser(username = "psvisnu15@gmail.com", roles = {"USER"})
    void estimationHistorySavesMultipleRecords() throws Exception {
        User user = userRepository.findByEmailIgnoreCase("psvisnu15@gmail.com").orElseThrow();
        int before = aiEstimationRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).size();

        mockMvc.perform(post("/user/estimator").with(csrf())
                        .param("location", "Chennai")
                        .param("plotSize", "1200")
                        .param("floors", "1")
                        .param("constructionType", "Residential")
                        .param("materialQuality", "Standard")
                        .param("landStatus", "Already Own Land"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/user/estimator").with(csrf())
                        .param("location", "Bangalore")
                        .param("plotSize", "2400")
                        .param("floors", "2")
                        .param("constructionType", "Residential")
                        .param("materialQuality", "Premium")
                        .param("landStatus", "Needs to Buy Land"))
                .andExpect(status().isOk());

        List<AIEstimation> history = aiEstimationRepository.findByUserIdOrderByCreatedAtDesc(user.getId());
        assertThat(history).hasSize(before + 2);

        // View saved estimate & adjust inputs & delete
        AIEstimation latest = history.get(0);
        mockMvc.perform(get("/user/estimator/" + latest.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(latest.getFormattedEstimatedCost())));

        mockMvc.perform(get("/user/estimator?fromId=" + latest.getId()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/user/estimator?fresh=true"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/user/estimator/" + latest.getId() + "/delete").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/user/estimator/history"));

        assertThat(aiEstimationRepository.findByUserIdOrderByCreatedAtDesc(user.getId())).hasSize(before + 1);
    }

    @Test
    @WithMockUser(username = "psvisnu15@gmail.com", roles = {"USER"})
    void costEstimatorCalculatesExactIndianMarketNumbersAndHandlesInvalidInputs() throws Exception {
        // Chennai Residential Standard, 650 sq ft x 1 floor = 650 sq ft, Own Land
        // Effective rate = round(1850 * 1.00 * 1.06) = 1961 / sq ft -> 650 * 1961 = 12,74,650
        AIEstimation smallRes = geminiService.generateEstimation(
                null, "Chennai", new BigDecimal("650"), 1, "Residential", "Standard", "Already Own Land");
        assertThat(smallRes.getEstimatedCost()).isEqualByComparingTo(new BigDecimal("1274650.00"));
        assertThat(smallRes.getFormattedEstimatedCost()).isEqualTo("₹12,74,650");
        assertThat(smallRes.getFormattedCostSummary()).isEqualTo("₹12.75 Lakhs");

        GeminiService.TaskBreakdownSummary resSummary = geminiService.resolveTaskBreakdown(smallRes);
        assertThat(resSummary.phases()).hasSize(7);
        assertThat(resSummary.phases().stream().mapToInt(GeminiService.TaskPhase::percentage).sum()).isEqualTo(100);
        assertThat(resSummary.phases().stream().map(GeminiService.TaskPhase::amount).reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo(resSummary.buildingCost());
        assertThat(resSummary.phases().get(0).formattedAmount()).isEqualTo("₹1,52,958");
        assertThat(resSummary.phases().get(1).formattedAmount()).isEqualTo("₹2,93,170");

        // Multi-floor Commercial Ultra-Luxury should use DIFFERENT phase weights (not fixed) and sum to exact total
        AIEstimation multiComm = geminiService.generateEstimation(
                null, "Chennai", new BigDecimal("1500"), 3, "Commercial", "Ultra-Luxury", "Needs to Buy Land");
        GeminiService.TaskBreakdownSummary commSummary = geminiService.resolveTaskBreakdown(multiComm);
        assertThat(commSummary.includesLand()).isTrue();
        assertThat(commSummary.landCost()).isEqualByComparingTo(new BigDecimal("9000000"));
        assertThat(commSummary.phases().stream().mapToInt(GeminiService.TaskPhase::percentage).sum()).isEqualTo(100);
        assertThat(commSummary.phases().stream().map(GeminiService.TaskPhase::amount).reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo(commSummary.buildingCost());
        assertThat(commSummary.phases().get(1).percentage()).isNotEqualTo(resSummary.phases().get(1).percentage());

        // Estimator result HTML should render Task-Wise breakdown & budget-amount-display, never 60% Material / 40% Labor
        mockMvc.perform(post("/user/estimator").with(csrf())
                        .param("location", "Chennai")
                        .param("plotSize", "650")
                        .param("floors", "1")
                        .param("constructionType", "Residential")
                        .param("materialQuality", "Standard")
                        .param("landStatus", "Already Own Land"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Task-Wise Cost Breakdown &amp; Graph Analysis")))
                .andExpect(content().string(containsString("budget-amount-display")))
                .andExpect(content().string(containsString("₹12,74,650")));

        // Invalid numeric inputs return form cleanly instead of 500 error
        mockMvc.perform(post("/user/estimator").with(csrf())
                        .param("location", "Chennai")
                        .param("plotSize", "-100")
                        .param("floors", "1")
                        .param("constructionType", "Residential")
                        .param("materialQuality", "Standard"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("errorMsg"));

        mockMvc.perform(post("/user/estimator").with(csrf())
                        .param("location", "Chennai")
                        .param("plotSize", "abc")
                        .param("floors", "2")
                        .param("constructionType", "Residential")
                        .param("materialQuality", "Standard"))
                .andExpect(status().isOk())
                .andExpect(model().attributeExists("errorMsg"));
    }

    @Test
    void passwordResetTokenLifecycleWorks() {
        User client = userRepository.findByEmailIgnoreCase("psvisnu15@gmail.com").orElseThrow();
        PasswordResetService.ResetRequestResult res = passwordResetService.createResetTokenAndNotify(client.getEmail(), "http://localhost:8080");
        assertThat(res.devResetLink()).contains("/reset-password?token=");
        String token = res.devResetLink().substring(res.devResetLink().indexOf("token=") + 6);

        assertThat(passwordResetService.isValidToken(token)).isTrue();
        passwordResetService.resetPassword(token, "NewPass#123");
        assertThat(passwordResetService.isValidToken(token)).isFalse();
        assertThat(tokenRepository.findByToken(token).orElseThrow().isUsed()).isTrue();
    }

    @Test
    void appointmentDoubleBookingCancellationAndMessagingWork() {
        User client = userRepository.findByEmailIgnoreCase("psvisnu15@gmail.com").orElseThrow();
        Builder builder = builderRepository.findByVerificationStatus("APPROVED").get(0);
        LocalDate date = LocalDate.now().plusDays(10);
        LocalTime time = LocalTime.of(10, 30);

        Appointment app = appointmentService.bookAppointment(client, builder, date, time, "Initial site plan review");
        assertThat(app.getStatus()).isEqualTo("PENDING");

        // Double booking same slot must fail
        assertThatThrownBy(() -> appointmentService.bookAppointment(client, builder, date, time, "Duplicate slot"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("already booked");

        // Client cancels -> slot freed & status updated
        Appointment cancelled = appointmentService.cancelAppointmentByClient(app.getId(), client);
        assertThat(cancelled.getStatus()).isEqualTo("CANCELLED");

        // Direct messaging round-trip
        DirectMessage sent = directMessageService.sendMessage(client, builder.getUser(), "Hi, can we discuss a quote?");
        assertThat(sent.getId()).isNotNull();
        assertThat(directMessageService.getUnreadCount(builder.getUser().getId())).isGreaterThanOrEqualTo(1);

        List<DirectMessage> convo = directMessageService.getConversationAndMarkRead(builder.getUser(), client);
        assertThat(convo).isNotEmpty();
        assertThat(directMessageRepository.findById(sent.getId()).orElseThrow().isRead()).isTrue();
    }

    @Test
    @WithMockUser(username = "psvisnu15@gmail.com", roles = {"USER"})
    void ajaxAiChatReturnsStructuredResponseAndPersistsSession() throws Exception {
        mockMvc.perform(post("/user/chat/send-ajax").with(csrf())
                        .param("message", "What is the roof slab cost in India?"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.sessionId").isNotEmpty())
                .andExpect(jsonPath("$.isNewSession").value(true))
                .andExpect(jsonPath("$.aiResponse").isNotEmpty());
    }

    @Test
    void themeAssetsArePubliclyAccessible() throws Exception {
        mockMvc.perform(get("/css/style.css")).andExpect(status().isOk());
        mockMvc.perform(get("/js/structify-ui.js")).andExpect(status().isOk());
    }

    @Test
    void fileStorageValidatesExtensionsAndStoresLocally() {
        MockMultipartFile validImg = new MockMultipartFile("file", "house.png", "image/png", new byte[]{1, 2, 3, 4});
        String url = fileStorageService.storeImage(validImg, "test-projects");
        assertThat(url).startsWith("/uploads/test-projects/").endsWith(".png");

        MockMultipartFile badFile = new MockMultipartFile("file", "script.exe", "application/octet-stream", new byte[]{1, 2});
        assertThatThrownBy(() -> fileStorageService.storeImage(badFile, "test-projects"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unsupported");
    }
}
