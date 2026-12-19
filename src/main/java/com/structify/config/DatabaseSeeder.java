package com.structify.config;

import com.structify.model.Role;
import com.structify.model.User;
import com.structify.model.Builder;
import com.structify.model.Project;
import com.structify.model.ProjectImage;
import com.structify.repository.RoleRepository;
import com.structify.repository.UserRepository;
import com.structify.repository.BuilderRepository;
import com.structify.repository.ProjectRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;

@Component
public class DatabaseSeeder implements CommandLineRunner {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private BuilderRepository builderRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

    @Override
    public void run(String... args) throws Exception {
        // Drop legacy Hibernate-created columns & old ai_estimations unique constraint on user_id (now supports history)
        try {
            jdbcTemplate.execute("ALTER TABLE builders DROP COLUMN IF EXISTS address");
            jdbcTemplate.execute("ALTER TABLE builders DROP COLUMN IF EXISTS business_name");
            jdbcTemplate.execute("ALTER TABLE builders DROP COLUMN IF EXISTS phone");
            System.out.println(">>> SEEDER: Successfully cleaned up legacy columns from builders table.");
        } catch (Exception e) {
            System.err.println(">>> SEEDER WARNING: Column clean-up failed: " + e.getMessage());
        }

        // Remove single-estimation-per-user unique constraint so estimation history works on existing DBs
        dropUniqueConstraintOnAiEstimationsUserId();

        // 1. Seed Roles if missing
        ensureRoleExists("ROLE_USER");
        ensureRoleExists("ROLE_BUILDER");
        ensureRoleExists("ROLE_ADMIN");

        // 2. Seed System Admin Account
        seedUser("pskartik31@gmail.com", "Kartik@2006", "ROLE_ADMIN");
        System.out.println(">>> SEEDER: System Admin configured successfully: pskartik31@gmail.com");

        // 4. Seed User Client Account requested by User
        seedUser("psvisnu15@gmail.com", "Visnu@2000", "ROLE_USER");
        System.out.println(">>> SEEDER: Client Account configured successfully: psvisnu15@gmail.com");

        // 5. Seed 10 Real-Life Builder Accounts with Unique Budget Ranges (10L - 1Cr), Unique Ratings, & Images
        seedAll10Builders();
    }

    private User seedUser(String email, String rawPassword, String roleName) {
        Role role = roleRepository.findByName(roleName)
                .orElseThrow(() -> new IllegalStateException(roleName + " was not found."));

        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (user == null) {
            user = new User(email.toLowerCase().trim(), passwordEncoder.encode(rawPassword), role, "ACTIVE");
            user = userRepository.save(user);
            System.out.println(">>> SEEDER: Seeded account: " + email);
        }
        return user;
    }

    private void seedAll10Builders() {
        // Builder 1 - Apex Structural Constructions
        seedFullBuilder(
                "apex.constructions@structify.com", "ApexBuilder#2026",
                "Apex Structural Constructions Ltd", "LIC-TN-8801", 14,
                "Residential Villa Construction", "+91 98401 23451", "Chennai, Tamil Nadu",
                1500000, 9000000, 4.9, // ₹15 Lakhs to ₹90 Lakhs
                "https://images.unsplash.com/photo-1560518883-ce09059eeffa?auto=format&fit=crop&w=400&q=80",
                "Premier residential villa contractor in South India, specializing in turnkey luxury homes, modern RCC framed structures, and vastu-compliant architecture.",
                "Grand Emerald Luxury Villa", "4,500 sq.ft 3-story luxury villa with private swimming pool, home automation, and Italian marble flooring.", 8500000, "ECR Chennai",
                new String[]{
                        "https://images.unsplash.com/photo-1600585154340-be6161a56a0c?auto=format&fit=crop&w=1200&q=80",
                        "https://images.unsplash.com/photo-1600596542815-ffad4c1539a9?auto=format&fit=crop&w=1200&q=80"
                },
                "Ocean View Beach House", "Custom coastal bungalow with weather-resistant reinforced concrete framing and sea-facing balconies.", 4500000, "Mahabalipuram",
                new String[]{
                        "https://images.unsplash.com/photo-1512917774080-9991f1c4c750?auto=format&fit=crop&w=1200&q=80",
                        "https://images.unsplash.com/photo-1613977257363-707ba9348227?auto=format&fit=crop&w=1200&q=80"
                }
        );

        // Builder 2 - Royal Heritage
        seedFullBuilder(
                "royal.heritage@structify.com", "RoyalBuilder#2026",
                "Royal Heritage Builders & Developers", "LIC-KA-4420", 18,
                "High-End Bungalows & Heritage Restoration", "+91 98802 34562", "Bangalore, Karnataka",
                2500000, 10000000, 4.8, // ₹25 Lakhs to ₹1 Crore
                "https://images.unsplash.com/photo-1541888946425-d81bb19240f5?auto=format&fit=crop&w=400&q=80",
                "Award-winning heritage construction & luxury bungalow developers. Known for handcrafted timber, stone masonry, and smart home integration.",
                "Indiranagar Modern Courtyard Residence", "Architectural masterpiece incorporating traditional brick courtyard layout with modern solar roofing.", 9500000, "Indiranagar Bangalore",
                new String[]{
                        "https://images.unsplash.com/photo-1600585154526-990dced4db0d?auto=format&fit=crop&w=1200&q=80",
                        "https://images.unsplash.com/photo-1600607687939-ce8a6c25118c?auto=format&fit=crop&w=1200&q=80"
                },
                "Whitefield Duplex Estate", "Spacious 5-BHK duplex bungalow crafted with Italian marble finishes and expansive garden patio.", 6800000, "Whitefield Bangalore",
                new String[]{
                        "https://images.unsplash.com/photo-1600566753190-17f0baa2a6c3?auto=format&fit=crop&w=1200&q=80",
                        "https://images.unsplash.com/photo-1600573472591-ee6b68d14c68?auto=format&fit=crop&w=1200&q=80"
                }
        );

        // Builder 3 - Prime Skyline
        seedFullBuilder(
                "prime.skyline@structify.com", "PrimeBuilder#2026",
                "Prime Skyline Infrastructure Pvt Ltd", "LIC-MH-9912", 12,
                "Commercial Buildings & Office Spaces", "+91 98203 45673", "Mumbai, Maharashtra",
                3000000, 9500000, 4.7, // ₹30 Lakhs to ₹95 Lakhs
                "https://images.unsplash.com/photo-1486406146926-c627a92ad1ab?auto=format&fit=crop&w=400&q=80",
                "Leading commercial civil contractors specializing in multi-story office complexes, IT parks, glass façade systems, and heavy foundation engineering.",
                "Bandra Tech Hub Commercial Tower", "G+8 commercial glass façade office building equipped with central HVAC and high-speed elevators.", 8800000, "Bandra East Mumbai",
                new String[]{
                        "https://images.unsplash.com/photo-1486406146926-c627a92ad1ab?auto=format&fit=crop&w=1200&q=80",
                        "https://images.unsplash.com/photo-1497366216548-37526070297c?auto=format&fit=crop&w=1200&q=80"
                },
                "BKC Corporate Suite Shell", "High-grade structural steel and post-tensioned slab corporate office space.", 7200000, "BKC Mumbai",
                new String[]{
                        "https://images.unsplash.com/photo-1497215728101-856f4ea42174?auto=format&fit=crop&w=1200&q=80",
                        "https://images.unsplash.com/photo-1497366811353-6870744d04b2?auto=format&fit=crop&w=1200&q=80"
                }
        );

        // Builder 4 - Titan Civil
        seedFullBuilder(
                "titan.civil@structify.com", "TitanBuilder#2026",
                "Titan Civil Engineering Solutions", "LIC-TS-5534", 15,
                "Industrial Warehouses & Structural Steel", "+91 98494 56784", "Hyderabad, Telangana",
                2000000, 8000000, 4.5, // ₹20 Lakhs to ₹80 Lakhs
                "https://images.unsplash.com/photo-1503387762-592deb58ef4e?auto=format&fit=crop&w=400&q=80",
                "Industrial construction experts engineering heavy duty steel structures, cold storage units, manufacturing plants, and pre-engineered warehouses.",
                "Gachibowli Logistics Hub Park", "50,000 sq.ft pre-engineered steel warehouse featuring heavy duty epoxy flooring and solar panel roof.", 7500000, "Gachibowli Hyderabad",
                new String[]{
                        "https://images.unsplash.com/photo-1590381105924-c72589b9ef3f?auto=format&fit=crop&w=1200&q=80",
                        "https://images.unsplash.com/photo-1503387762-592deb58ef4e?auto=format&fit=crop&w=1200&q=80"
                },
                "Patancheru Manufacturing Plant", "Turnkey manufacturing plant facility with overhead crane gantries and heavy concrete foundation.", 5200000, "Patancheru Hyderabad",
                new String[]{
                        "https://images.unsplash.com/photo-1581094794329-c8112a89af12?auto=format&fit=crop&w=1200&q=80",
                        "https://images.unsplash.com/photo-1581092160607-ee22621dd758?auto=format&fit=crop&w=1200&q=80"
                }
        );

        // Builder 5 - Harmony Homes
        seedFullBuilder(
                "harmony.homes@structify.com", "HarmonyBuilder#2026",
                "Harmony Urban Homes & Apartments", "LIC-DL-7721", 10,
                "Modern Apartment Complexes & Gated Communities", "+91 98105 67895", "New Delhi, Delhi",
                1000000, 6000000, 4.3, // ₹10 Lakhs to ₹60 Lakhs
                "https://images.unsplash.com/photo-1545324418-cc1a3fa10c00?auto=format&fit=crop&w=400&q=80",
                "Urban residential developers delivering stylish, space-optimized apartment buildings, gated community amenities, and energy-efficient building shells.",
                "Vasant Kunj Heights Apartments", "4-Story boutique apartment building with basement parking and rooftop terrace.", 5800000, "Vasant Kunj Delhi",
                new String[]{
                        "https://images.unsplash.com/photo-1545324418-cc1a3fa10c00?auto=format&fit=crop&w=1200&q=80",
                        "https://images.unsplash.com/photo-1567496898669-ee935f5f647a?auto=format&fit=crop&w=1200&q=80"
                },
                "Gurgaon Skyline Residences", "Gated residential apartment block with earthquake-resistant structure and clubhouse.", 3500000, "Gurgaon NCR",
                new String[]{
                        "https://images.unsplash.com/photo-1574362848149-11496d93a7c7?auto=format&fit=crop&w=1200&q=80",
                        "https://images.unsplash.com/photo-1515263487990-61b07816f324?auto=format&fit=crop&w=1200&q=80"
                }
        );

        // Builder 6 - Blueprint Infra
        seedFullBuilder(
                "blueprint.infra@structify.com", "BlueprintBuilder#2026",
                "Blueprint Infra Projects Pvt Ltd", "LIC-MH-3389", 7,
                "Structural Retrofitting & Building Renovation", "+91 98226 78906", "Pune, Maharashtra",
                1200000, 4500000, 4.6, // ₹12 Lakhs to ₹45 Lakhs
                "https://images.unsplash.com/photo-1504307651254-35680f356dfd?auto=format&fit=crop&w=400&q=80",
                "Renovation & structural repair specialists proficient in seismic retrofitting, floor additions, home remodeling, and structural reinforcement.",
                "Kothrud Villa Structural Expansion", "Vertical addition of 2 additional floors with jacketing and column strengthening.", 4200000, "Kothrud Pune",
                new String[]{
                        "https://images.unsplash.com/photo-1504307651254-35680f356dfd?auto=format&fit=crop&w=1200&q=80",
                        "https://images.unsplash.com/photo-1581092335397-9583fe92d232?auto=format&fit=crop&w=1200&q=80"
                },
                "Viman Nagar Commercial Retrofit", "Complete structural overhaul and exterior modern elevation makeover.", 2800000, "Viman Nagar Pune",
                new String[]{
                        "https://images.unsplash.com/photo-1517581177682-a085bb7ffb15?auto=format&fit=crop&w=1200&q=80",
                        "https://images.unsplash.com/photo-1503387762-592deb58ef4e?auto=format&fit=crop&w=1200&q=80"
                }
        );

        // Builder 7 - Horizon Constructions
        seedFullBuilder(
                "horizon.constructions@structify.com", "HorizonBuilder#2026",
                "Horizon Construction & Interior Co", "LIC-KL-1145", 9,
                "Eco-Friendly & Kerala Architecture Homes", "+91 98477 89017", "Kochi, Kerala",
                1800000, 5500000, 4.4, // ₹18 Lakhs to ₹55 Lakhs
                "https://images.unsplash.com/photo-1580587771525-78b9dba3b914?auto=format&fit=crop&w=400&q=80",
                "Eco-friendly green building contractors combining traditional Kerala sloping roof architecture with solar power integration and rainwater harvesting.",
                "Marine Drive Backwater Villa", "Waterfront eco-residence built using terracotta tiles and teakwood trusses.", 4900000, "Marine Drive Kochi",
                new String[]{
                        "https://images.unsplash.com/photo-1580587771525-78b9dba3b914?auto=format&fit=crop&w=1200&q=80",
                        "https://images.unsplash.com/photo-1600585154340-be6161a56a0c?auto=format&fit=crop&w=1200&q=80"
                },
                "Fort Kochi Heritage Eco Stay", "Heritage homestay restoration with natural ventilation and bio-septic tank system.", 3200000, "Fort Kochi",
                new String[]{
                        "https://images.unsplash.com/photo-1512917774080-9991f1c4c750?auto=format&fit=crop&w=1200&q=80",
                        "https://images.unsplash.com/photo-1600596542815-ffad4c1539a9?auto=format&fit=crop&w=1200&q=80"
                }
        );

        // Builder 8 - Sterling Heights
        seedFullBuilder(
                "sterling.heights@structify.com", "SterlingBuilder#2026",
                "Sterling Heights Builders & Developers", "LIC-AP-6678", 16,
                "Luxury Penthouse & Independent Floor Projects", "+91 98488 90128", "Visakhapatnam, Andhra Pradesh",
                3500000, 8500000, 4.9, // ₹35 Lakhs to ₹85 Lakhs
                "https://images.unsplash.com/photo-1513694203232-719a280e022f?auto=format&fit=crop&w=400&q=80",
                "High-end luxury builder offering sea-facing penthouses, gated row houses, and premium interior finishings across coastal Andhra Pradesh.",
                "RK Beach Seafront Penthouse", "Ultra-luxury penthouse featuring panoramic ocean views and private infinity plunge pool.", 8200000, "RK Beach Vizag",
                new String[]{
                        "https://images.unsplash.com/photo-1513694203232-719a280e022f?auto=format&fit=crop&w=1200&q=80",
                        "https://images.unsplash.com/photo-1600607687939-ce8a6c25118c?auto=format&fit=crop&w=1200&q=80"
                },
                "MVP Colony Executive Residence", "Premium 4-BHK independent floor house with private elevator.", 5500000, "MVP Colony Vizag",
                new String[]{
                        "https://images.unsplash.com/photo-1600566753190-17f0baa2a6c3?auto=format&fit=crop&w=1200&q=80",
                        "https://images.unsplash.com/photo-1600585154340-be6161a56a0c?auto=format&fit=crop&w=1200&q=80"
                }
        );

        // Builder 9 - Pinnacle Civil
        seedFullBuilder(
                "pinnacle.civil@structify.com", "PinnacleBuilder#2026",
                "Pinnacle Civil Construction Infrastructure", "LIC-GJ-2290", 13,
                "Institutional & Educational Infrastructure", "+91 98259 01239", "Ahmedabad, Gujarat",
                4000000, 9000000, 4.2, // ₹40 Lakhs to ₹90 Lakhs
                "https://images.unsplash.com/photo-1562774053-701939374585?auto=format&fit=crop&w=400&q=80",
                "Specialized contractors for schools, hospital wings, research centers, auditorium halls, and heavy concrete civil works.",
                "Science City Educational Complex Wing", "Institutional 3-story school building with indoor sports auditorium.", 8900000, "Science City Ahmedabad",
                new String[]{
                        "https://images.unsplash.com/photo-1562774053-701939374585?auto=format&fit=crop&w=1200&q=80",
                        "https://images.unsplash.com/photo-1541888946425-d81bb19240f5?auto=format&fit=crop&w=1200&q=80"
                },
                "SG Highway Multi-Specialty Clinic Shell", "Medical grade facility built with acoustic insulation and radiation shielding.", 6400000, "SG Highway Ahmedabad",
                new String[]{
                        "https://images.unsplash.com/photo-1519494026892-80bbd2d6fd0d?auto=format&fit=crop&w=1200&q=80",
                        "https://images.unsplash.com/photo-1486406146926-c627a92ad1ab?auto=format&fit=crop&w=1200&q=80"
                }
        );

        // Builder 10 - Greenfield Eco
        seedFullBuilder(
                "greenfield.eco@structify.com", "GreenfieldBuilder#2026",
                "Greenfield Eco Structures & Modular Build", "LIC-KA-8812", 6,
                "Modular Prefabricated & Net-Zero Solar Homes", "+91 98860 12340", "Mysuru, Karnataka",
                1000000, 3500000, 4.8, // ₹10 Lakhs to ₹35 Lakhs
                "https://images.unsplash.com/photo-1570129477492-45c003edd2be?auto=format&fit=crop&w=400&q=80",
                "Next-generation modular construction company engineering rapid-assembly prefabricated steel frame homes, net-zero energy villas, and sustainable habitats.",
                "Gokulam Net-Zero Solar Cottage", "100% solar powered energy-neutral cottage completed in 60 days.", 3400000, "Gokulam Mysuru",
                new String[]{
                        "https://images.unsplash.com/photo-1570129477492-45c003edd2be?auto=format&fit=crop&w=1200&q=80",
                        "https://images.unsplash.com/photo-1600585154526-990dced4db0d?auto=format&fit=crop&w=1200&q=80"
                },
                "Chamundi Foothills Prefab Villa", "Modern light-gauge steel framing (LGSF) 3-BHK bungalow.", 1800000, "Chamundi Mysuru",
                new String[]{
                        "https://images.unsplash.com/photo-1600596542815-ffad4c1539a9?auto=format&fit=crop&w=1200&q=80",
                        "https://images.unsplash.com/photo-1600573472591-ee6b68d14c68?auto=format&fit=crop&w=1200&q=80"
                }
        );
    }

    private Builder seedFullBuilder(
            String email,
            String rawPassword,
            String companyName,
            String licenseNo,
            int expYears,
            String specialization,
            String contactNumber,
            String location,
            double minBudget,
            double maxBudget,
            double rating,
            String profilePicUrl,
            String bio,
            String p1Title, String p1Desc, double p1Budget, String p1Loc, String[] p1Images,
            String p2Title, String p2Desc, double p2Budget, String p2Loc, String[] p2Images
    ) {
        Role role = roleRepository.findByName("ROLE_BUILDER")
                .orElseThrow(() -> new IllegalStateException("ROLE_BUILDER not found."));

        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (user == null) {
            user = new User(email.toLowerCase().trim(), passwordEncoder.encode(rawPassword), role, "ACTIVE");
            user = userRepository.save(user);
        }

        Builder builder = builderRepository.findByUser(user).orElse(null);
        if (builder != null) {
            System.out.println(">>> SEEDER: Builder profile already present for: " + companyName + " (" + email + ")");
            return builder;
        }

        builder = new Builder(
                user,
                companyName,
                licenseNo,
                expYears,
                specialization,
                contactNumber,
                location,
                "APPROVED"
        );
        builder.setBudgetRangeMin(BigDecimal.valueOf(minBudget));
        builder.setBudgetRangeMax(BigDecimal.valueOf(maxBudget));
        builder.setRating(BigDecimal.valueOf(rating));
        builder.setProfilePictureUrl(profilePicUrl);
        builder.setBio(bio);
        builder = builderRepository.save(builder);
        System.out.println(">>> SEEDER: Seeded approved builder profile for: " + companyName + " (" + email + ")");

        // Seed Project 1 with images
        Project proj1 = new Project(
                builder,
                p1Title,
                p1Desc,
                BigDecimal.valueOf(p1Budget),
                p1Loc,
                LocalDate.now().minusMonths(4)
        );
        for (String imgUrl : p1Images) {
            proj1.getImages().add(new ProjectImage(proj1, imgUrl));
        }
        projectRepository.save(proj1);

        // Seed Project 2 with images
        Project proj2 = new Project(
                builder,
                p2Title,
                p2Desc,
                BigDecimal.valueOf(p2Budget),
                p2Loc,
                LocalDate.now().minusMonths(10)
        );
        for (String imgUrl : p2Images) {
            proj2.getImages().add(new ProjectImage(proj2, imgUrl));
        }
        projectRepository.save(proj2);

        return builder;
    }

    private void ensureRoleExists(String roleName) {
        if (roleRepository.findByName(roleName).isEmpty()) {
            Role role = new Role();
            role.setName(roleName);
            roleRepository.save(role);
            System.out.println(">>> SEEDER: Seeded missing role " + roleName);
        }
    }

    private void dropUniqueConstraintOnAiEstimationsUserId() {
        try {
            // In H2 2.2.x, a FOREIGN KEY on ai_estimations(user_id) may reuse the old UNIQUE INDEX
            // from the legacy @OneToOne mapping, blocking DROP INDEX until the FK is temporarily dropped.
            java.util.List<String> uniqueIdxList = jdbcTemplate.queryForList(
                    "SELECT INDEX_NAME FROM INFORMATION_SCHEMA.INDEXES " +
                    "WHERE LOWER(TABLE_NAME) = 'ai_estimations' " +
                    "AND UPPER(INDEX_TYPE_NAME) = 'UNIQUE INDEX'",
                    String.class
            );
            if (!uniqueIdxList.isEmpty()) {
                // Find and temporarily drop any FK constraints referencing those unique indexes
                java.util.List<String> fks = jdbcTemplate.queryForList(
                        "SELECT CONSTRAINT_NAME FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS " +
                        "WHERE LOWER(TABLE_NAME) = 'ai_estimations' " +
                        "AND UPPER(CONSTRAINT_TYPE) = 'FOREIGN KEY'",
                        String.class
                );
                for (String fk : fks) {
                    if (fk != null && !fk.isBlank()) {
                        try { jdbcTemplate.execute("ALTER TABLE ai_estimations DROP CONSTRAINT IF EXISTS \"" + fk + "\""); } catch (Exception ignored) {}
                        try { jdbcTemplate.execute("ALTER TABLE ai_estimations DROP CONSTRAINT IF EXISTS " + fk); } catch (Exception ignored) {}
                    }
                }
                // Drop any UNIQUE constraint entries too
                java.util.List<String> ucs = jdbcTemplate.queryForList(
                        "SELECT CONSTRAINT_NAME FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS " +
                        "WHERE LOWER(TABLE_NAME) = 'ai_estimations' " +
                        "AND UPPER(CONSTRAINT_TYPE) = 'UNIQUE'",
                        String.class
                );
                for (String uc : ucs) {
                    if (uc != null && !uc.isBlank()) {
                        try { jdbcTemplate.execute("ALTER TABLE ai_estimations DROP CONSTRAINT IF EXISTS \"" + uc + "\""); } catch (Exception ignored) {}
                        try { jdbcTemplate.execute("ALTER TABLE ai_estimations DROP CONSTRAINT IF EXISTS " + uc); } catch (Exception ignored) {}
                    }
                }
                // Now drop the UNIQUE INDEX itself
                for (String idx : uniqueIdxList) {
                    if (idx != null && !idx.isBlank()) {
                        boolean dropped = false;
                        try {
                            jdbcTemplate.execute("DROP INDEX IF EXISTS \"" + idx + "\"");
                            dropped = true;
                        } catch (Exception e) {
                            try {
                                jdbcTemplate.execute("DROP INDEX IF EXISTS " + idx);
                                dropped = true;
                            } catch (Exception e2) {
                                System.err.println(">>> SEEDER WARNING: Failed to drop unique index " + idx + ": " + e2.getMessage());
                            }
                        }
                        if (dropped) {
                            System.out.println(">>> SEEDER: Dropped legacy unique index on ai_estimations: " + idx);
                        }
                    }
                }
                // Re-add a clean non-unique index + FK constraint
                try {
                    jdbcTemplate.execute("CREATE INDEX IF NOT EXISTS idx_ai_estimations_user_id ON ai_estimations(user_id)");
                    jdbcTemplate.execute("ALTER TABLE ai_estimations ADD CONSTRAINT fk_ai_estimations_user FOREIGN KEY (user_id) REFERENCES users(id)");
                    System.out.println(">>> SEEDER: Recreated non-unique FK index on ai_estimations(user_id).");
                } catch (Exception ignored) {}
            }
        } catch (Exception ignored) {
            // PostgreSQL path handled below
        }

        // PostgreSQL compatibility: drop any unique constraint/index on ai_estimations(user_id)
        try {
            java.util.List<String> pgConstraints = jdbcTemplate.queryForList(
                    "SELECT CONSTRAINT_NAME FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS " +
                    "WHERE LOWER(TABLE_NAME) = 'ai_estimations' AND UPPER(CONSTRAINT_TYPE) = 'UNIQUE'",
                    String.class
            );
            for (String c : pgConstraints) {
                if (c != null && !c.isBlank()) {
                    try { jdbcTemplate.execute("ALTER TABLE ai_estimations DROP CONSTRAINT IF EXISTS \"" + c + "\""); } catch (Exception ignored) {}
                }
            }
        } catch (Exception ignored) {}
        try {
            java.util.List<String> pgIndexes = jdbcTemplate.queryForList(
                    "SELECT indexname FROM pg_indexes " +
                    "WHERE LOWER(tablename) = 'ai_estimations' " +
                    "AND indexdef ILIKE '%UNIQUE%' AND indexdef ILIKE '%user_id%'",
                    String.class
            );
            for (String idx : pgIndexes) {
                if (idx != null && !idx.isBlank()) {
                    try { jdbcTemplate.execute("DROP INDEX IF EXISTS \"" + idx + "\""); } catch (Exception ignored) {}
                }
            }
        } catch (Exception ignored) {}
    }
}
