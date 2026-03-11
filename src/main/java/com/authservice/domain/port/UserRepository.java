package com.authservice.domain.port;

import com.authservice.domain.model.User;
import com.authservice.domain.model.value.UserId;
import com.authservice.domain.model.value.Username;

import java.util.List;
import java.util.Optional;

/**
 * Port de persistance des utilisateurs (domaine).
 */
public interface UserRepository {

    Optional<User> findByUsername(Username username);

    Optional<User> findById(UserId id);

    boolean existsByUsername(Username username);

    boolean existsByEmail(String email);

    Optional<User> findByEmail(String email);

    User save(User user);

    List<User> findAllOrderByUsernameAsc(int offset, int limit);

    long count();
}
