package com.reloop.market.support;

import com.reloop.market.entity.BusinessProfile;
import com.reloop.market.entity.User;
import com.reloop.market.entity.enums.Role;
import com.reloop.market.entity.enums.VerificationStatus;
import com.reloop.market.repository.*;
import com.reloop.market.security.JwtService;
import com.reloop.market.security.UserPrincipal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public class TestDataHelper {

    @Autowired private NotificationRepository notificationRepository;
    @Autowired private ListingFlagRepository flagRepository;
    @Autowired private HandoverProofRepository handoverProofRepository;
    @Autowired private ExchangeRepository exchangeRepository;
    @Autowired private ExchangeRequestHistoryRepository historyRepository;
    @Autowired private ExchangeRequestRepository requestRepository;
    @Autowired private ListingImageRepository imageRepository;
    @Autowired private MaterialListingRepository listingRepository;
    @Autowired private BusinessProfileRepository profileRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    public void resetDatabase() {
        notificationRepository.deleteAll();
        flagRepository.deleteAll();
        handoverProofRepository.deleteAll();
        exchangeRepository.deleteAll();
        historyRepository.deleteAll();
        requestRepository.deleteAll();
        imageRepository.deleteAll();
        listingRepository.deleteAll();
        profileRepository.deleteAll();
        userRepository.deleteAll();
    }

    public UserWithToken createUser(String name, String email, Role role, String orgName) {
        User user = new User();
        user.setName(name);
        user.setEmail(email.toLowerCase());
        user.setPasswordHash(passwordEncoder.encode("TestPass123!"));
        user.setRole(role);
        User savedUser = userRepository.save(user);

        BusinessProfile profile = new BusinessProfile();
        profile.setUser(savedUser);
        profile.setOrganizationName(orgName);
        profile.setBusinessType(role == Role.VERIFIER ? "Network Verifier" : "Circular Partner");
        profile.setVerificationStatus(VerificationStatus.VERIFIED);
        profile.setServiceArea("Metro Zone");
        profile.setAreaCode("560001");
        profile.setLatitude(new BigDecimal("12.971600"));
        profile.setLongitude(new BigDecimal("77.594600"));
        BusinessProfile savedProfile = profileRepository.save(profile);

        String token = jwtService.generateToken(new UserPrincipal(savedUser, savedProfile.getId()));
        return new UserWithToken(savedUser, savedProfile, token);
    }

    public record UserWithToken(User user, BusinessProfile profile, String token) {}
}
