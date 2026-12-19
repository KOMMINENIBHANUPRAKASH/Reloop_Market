package com.reloop.market.security;

import com.reloop.market.entity.BusinessProfile;
import com.reloop.market.entity.User;
import com.reloop.market.repository.BusinessProfileRepository;
import com.reloop.market.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;
    private final BusinessProfileRepository businessProfileRepository;

    public CustomUserDetailsService(
        UserRepository userRepository,
        BusinessProfileRepository businessProfileRepository
    ) {
        this.userRepository = userRepository;
        this.businessProfileRepository = businessProfileRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = userRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new UsernameNotFoundException("User not found with email: " + email));
        Long profileId = businessProfileRepository.findByUserId(user.getId())
            .map(BusinessProfile::getId)
            .orElse(null);
        return new UserPrincipal(user, profileId);
    }
}
