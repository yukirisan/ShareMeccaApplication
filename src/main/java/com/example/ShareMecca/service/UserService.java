package com.example.ShareMecca.service;

import com.example.ShareMecca.model.User;
import com.example.ShareMecca.repository.UserRepository;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class UserService {

  private final UserRepository userRepository;

  private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

  public UserService(UserRepository userRepository) {
    this.userRepository = userRepository;
  }

  // 入力内容の確認だけを行う
  public void validateRegistration(String name, String password, String passwordConfirm) {

    if (name == null || name.trim().isEmpty() || name.trim().length() > 50) {
      throw new IllegalArgumentException("ユーザー名は1～50文字で入力してください。");
    }

    // 半角英数字8文字以上か確認
    if (password == null || !password.matches("[A-Za-z0-9]{8,}")) {
      throw new IllegalArgumentException("パスワードは半角英数字8文字以上で入力してください。");
    }

    // パスワードが一致するか確認
    if (!password.equals(passwordConfirm)) {
      throw new IllegalArgumentException("パスワード（確認用）は同じ文字列を入力してください。");
    }

    String normalizedName = name.trim();

    // 同じユーザー名が存在するか確認
    if (userRepository.existsByName(normalizedName)) {
      throw new IllegalArgumentException("そのユーザー名はすでに使用されています。");
    }
  }

  // データベースにユーザーを登録する
  public void resister(String name, String password, String passwordConfirm) {

    // 登録直前にも入力内容を確認する
    validateRegistration(name, password, passwordConfirm);

    String normalizedName = name.trim();

    // パスワードを暗号化する
    String hashedPassword = passwordEncoder.encode(password);

    try {
      userRepository.save(new User(normalizedName, hashedPassword));

    } catch (DataIntegrityViolationException e) {

      throw new IllegalArgumentException("登録できませんでした。ユーザー名を確認してください。");
    }
  }

  // ログイン認証
  public Optional<User> authenticate(String name, String password) {

    if (name == null || name.trim().isEmpty() || password == null || password.isEmpty()) {
      return Optional.empty();
    }

    return userRepository
        .findByName(name.trim())
        .filter(user -> passwordEncoder.matches(password, user.getPassword()));
  }

  public Optional<User> findById(Long userId) {
    return userRepository.findById(userId);
  }

  public void updateAccount(
      Long userId,
      String newName,
      String currentPassword,
      String newPassword,
      String newPasswordConfirm) {

    if (userId == null) {
      throw new IllegalArgumentException("ログイン情報を確認できませんでした。");
    }

    User user =
        userRepository
            .findById(userId)
            .orElseThrow(() -> new IllegalArgumentException("アカウントが見つかりませんでした。"));

    if (currentPassword == null || !passwordEncoder.matches(currentPassword, user.getPassword())) {
      throw new IllegalArgumentException("現在のパスワードが正しくありません。");
    }

    String normalizedName = newName == null ? "" : newName.trim();
    if (normalizedName.isEmpty() || normalizedName.length() > 50) {
      throw new IllegalArgumentException("ユーザー名は1～50文字で入力してください。");
    }

    Optional<User> nameOwner = userRepository.findByName(normalizedName);
    if (nameOwner.isPresent() && !nameOwner.get().getId().equals(userId)) {
      throw new IllegalArgumentException("そのユーザー名はすでに使用されています。");
    }

    boolean passwordChangeRequested =
        (newPassword != null && !newPassword.isEmpty())
            || (newPasswordConfirm != null && !newPasswordConfirm.isEmpty());

    if (passwordChangeRequested) {
      if (newPassword == null || !newPassword.matches("[A-Za-z0-9]{8,}")) {
        throw new IllegalArgumentException("新しいパスワードは半角英数字8文字以上で入力してください。");
      }
      if (!newPassword.equals(newPasswordConfirm)) {
        throw new IllegalArgumentException("新しいパスワード（確認用）は同じ文字列を入力してください。");
      }
      user.setPassword(passwordEncoder.encode(newPassword));
    }

    user.setName(normalizedName);

    try {
      userRepository.save(user);
    } catch (DataIntegrityViolationException e) {
      throw new IllegalArgumentException("アカウント情報を更新できませんでした。ユーザー名を確認してください。");
    }
  }
}
