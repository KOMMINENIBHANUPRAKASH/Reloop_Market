package com.reloop.market.service;

import com.reloop.market.dto.auth.*;
import com.reloop.market.entity.BusinessProfile;
import com.reloop.market.entity.User;
import com.reloop.market.entity.enums.Role;
import com.reloop.market.entity.enums.VerificationStatus;
import com.reloop.market.exception.ConflictException;
import com.reloop.market.exception.ForbiddenException;
import com.reloop.market.exception.ResourceNotFoundException;
import com.reloop.market.exception.UnauthorizedException;
import com.reloop.market.repository.BusinessProfileRepository;
import com.reloop.market.repository.UserRepository;
import com.reloop.market.security.JwtService;
import com.reloop.market.security.UserPrincipal;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final BusinessProfileRepository businessProfileRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;

    public AuthService(
        UserRepository userRepository,
        BusinessProfileRepository businessProfileRepository,
        PasswordEncoder passwordEncoder,
        AuthenticationManager authenticationManager,
        JwtService jwtService
    ) {
        this.userRepository = userRepository;
        this.businessProfileRepository = businessProfileRepository;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (request.role() == Role.VERIFIER) {
            throw new ForbiddenException("Verifier accounts cannot be self-registered");
        }
        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new ConflictException("An account with this email already exists");
        }

        String displayName = (request.name() != null && !request.name().isBlank())
            ? request.name().trim()
            : request.organizationName().trim();

        User user = new User();
        user.setName(displayName);
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        // Public registration always creates an ORGANIZATION account
        user.setRole(Role.ORGANIZATION);
        User savedUser = userRepository.save(user);

        BusinessProfile profile = new BusinessProfile();
        profile.setUser(savedUser);
        profile.setOrganizationName(request.organizationName().trim());
        profile.setBusinessType(request.businessType().trim());
        // Always derived by server; never trusted from client
        profile.setVerificationStatus(VerificationStatus.PENDING);
        profile.setServiceArea(request.serviceArea().trim());
        profile.setAreaCode(request.areaCode() != null && !request.areaCode().isBlank()
            ? request.areaCode().trim()
            : null);
        profile.setLatitude(request.latitude());
        profile.setLongitude(request.longitude());
        BusinessProfile savedProfile = businessProfileRepository.save(profile);

        UserPrincipal principal = new UserPrincipal(savedUser, savedProfile.getId());
        String token = jwtService.generateToken(principal);
        return new AuthResponse(
            token,
            "Bearer",
            jwtService.getExpirationMs(),
            toUserDto(savedUser),
            toProfileDto(savedProfile)
        );
    }

    @Transactional(readOnly = true)
    public AuthResponse login(LoginRequest request) {
        String normalizedEmail = request.email().trim().toLowerCase();
        Authentication authentication;
        try {
            authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(normalizedEmail, request.password())
            );
        } catch (AuthenticationException ex) {
            throw new UnauthorizedException("Invalid email or password");
        }

        UserPrincipal principal = (UserPrincipal) authentication.getPrincipal();
        User user = userRepository.findById(principal.getId())
            .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));
        BusinessProfile profile = businessProfileRepository.findByUserId(user.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Business profile not found"));

        String token = jwtService.generateToken(principal);
        return new AuthResponse(
            token,
            "Bearer",
            jwtService.getExpirationMs(),
            toUserDto(user),
            toProfileDto(profile)
        );
    }

    @Transactional(readOnly = true)
    public CurrentUserResponse getCurrentUser(UserPrincipal principal) {
        User user = userRepository.findById(principal.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));
        BusinessProfile profile = businessProfileRepository.findByUserId(user.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Business profile not found"));
        return new CurrentUserResponse(toUserDto(user), toProfileDto(profile));
    }

    @Transactional
    public CurrentUserResponse updateProfile(UserPrincipal principal, UpdateProfileRequest request) {
        User user = userRepository.findById(principal.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));
        BusinessProfile profile = businessProfileRepository.findByUserId(user.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Business profile not found"));

        user.setName(request.name().trim());
        profile.setOrganizationName(request.organizationName().trim());
        profile.setBusinessType(request.businessType().trim());
        profile.setServiceArea(request.serviceArea().trim());
        profile.setAreaCode(request.areaCode() != null ? request.areaCode().trim() : null);
        profile.setLatitude(request.latitude());
        profile.setLongitude(request.longitude());

        User savedUser = userRepository.save(user);
        BusinessProfile savedProfile = businessProfileRepository.save(profile);
        return new CurrentUserResponse(toUserDto(savedUser), toProfileDto(savedProfile));
    }

    @Transactional
    public AuthResponse updateCredentials(UserPrincipal principal, UpdateCredentialsRequest request) {
        User user = userRepository.findById(principal.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));
        BusinessProfile profile = businessProfileRepository.findByUserId(user.getId())
            .orElseThrow(() -> new ResourceNotFoundException("Business profile not found"));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            throw new IllegalArgumentException("Current password is incorrect");
        }

        String normalizedNewEmail = null;
        if (request.newEmail() != null) {
            if (request.newEmail().isBlank()) {
                throw new IllegalArgumentException("New email cannot be blank");
            }
            normalizedNewEmail = request.newEmail().trim().toLowerCase();
        }

        boolean emailChanged = normalizedNewEmail != null && !normalizedNewEmail.equalsIgnoreCase(user.getEmail());
        boolean passwordChanged = request.newPassword() != null;

        if (passwordChanged && request.newPassword().isBlank()) {
            throw new IllegalArgumentException("New password cannot be blank");
        }
        if (!emailChanged && !passwordChanged) {
            throw new IllegalArgumentException("Provide a new email address or a new password to update");
        }

        if (emailChanged) {
            userRepository.findByEmailIgnoreCase(normalizedNewEmail).ifPresent(existing -> {
                if (!existing.getId().equals(user.getId())) {
                    throw new ConflictException("An account with this email already exists");
                }
            });
            user.setEmail(normalizedNewEmail);
        }

        if (passwordChanged) {
            user.setPasswordHash(passwordEncoder.encode(request.newPassword()));
        }

        User savedUser = userRepository.save(user);
        UserPrincipal updatedPrincipal = new UserPrincipal(savedUser, profile.getId());
        String freshToken = jwtService.generateToken(updatedPrincipal);

        return new AuthResponse(
            freshToken,
            "Bearer",
            jwtService.getExpirationMs(),
            toUserDto(savedUser),
            toProfileDto(profile)
        );
    }

    public static UserSummaryDto toUserDto(User user) {
        return new UserSummaryDto(
            user.getId(),
            user.getName(),
            user.getEmail(),
            user.getRole(),
            user.getCreatedAt()
        );
    }

    public static BusinessProfileDto toProfileDto(BusinessProfile profile) {
        return new BusinessProfileDto(
            profile.getId(),
            profile.getUser().getId(),
            profile.getOrganizationName(),
            profile.getBusinessType(),
            profile.getVerificationStatus(),
            profile.getServiceArea(),
            profile.getAreaCode(),
            profile.getLatitude(),
            profile.getLongitude(),
            profile.getCreatedAt(),
            profile.getUpdatedAt()
        );
    }
}
