package com.example.ShareMecca.repository;

import com.example.ShareMecca.model.User;
import java.util.Optional;
import org.springframework.data.repository.CrudRepository;

/**
 * ユーザー情報を操作するためのリポジトリインターフェース
 */
public interface UserRepository extends CrudRepository<User, Long> {
  boolean existsByName(String name);
  Optional<User> findByName(String name);
}