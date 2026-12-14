package com.example.ShareMecca.service;

import com.example.ShareMecca.dto.AdminUserView;
import com.example.ShareMecca.model.User;
import java.util.List;
import com.example.ShareMecca.repository.UserRepository;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
/**
 * ユーザー管理に関するサービスクラス
 */
@Service
public class UserService {

  private final UserRepository userRepository;
  private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

  public UserService(UserRepository userRepository) {
    this.userRepository = userRepository;
  }

  // ユーザー登録時の入力内容を検証するメソッド
  public void validateRegistration(
      String name,
      String password,
      String passwordConfirm) {

    if (name == null || name.trim().isEmpty() || name.trim().length() > 50)
        throw new IllegalArgumentException("ユーザー名は1～50文字で入力してください。");
    if (password == null || !password.matches("[A-Za-z0-9]{8,}"))
        throw new IllegalArgumentException(
            "パスワードは半角英数字8文字以上で入力してください。");
    if (!password.equals(passwordConfirm))
        throw new IllegalArgumentException(
          "パスワード（確認用）は同じ文字列を入力してください。");
    String normalizedName = name.trim();
    if (userRepository.existsByName(normalizedName))
        throw new IllegalArgumentException("そのユーザー名はすでに使用されています。");
  }

  // データベースにユーザーを登録するメソッド
  public void resister(String name, String password, String passwordConfirm) {
    validateRegistration(name, password, passwordConfirm);
    String normalizedName = name.trim();
    String hashedPassword = passwordEncoder.encode(password);
    try {
      userRepository.save(new User(normalizedName, hashedPassword));
    } catch (DataIntegrityViolationException e) {
      throw new IllegalArgumentException(
         "登録できませんでした。ユーザー名を確認してください。");
    }
  }

  // ユーザー認証を行うメソッド
  public Optional<User> authenticate(String name, String password) {
    if (name == null || name.trim().isEmpty()
        || password == null || password.isEmpty()) {
      return Optional.empty();
    }

    return userRepository.findByName(name.trim()).filter(user ->
        passwordEncoder.matches(password, user.getPassword()));
  }

  // ユーザーIDでユーザー情報を取得するメソッド
  public Optional<User> findById(Long userId) {
    return userRepository.findById(userId);
  }

  // 管理者設定が両方とも未指定なら処理を省略する。
  // 指定時は入力を検証し、パスワードをハッシュ化して管理者を登録する。
  public void initializeAdmin(String name, String password) {
    if (name == null && password == null) {
      return;
    }
    if (name == null || name.isBlank() || name.trim().length() > 50
        || password == null || !password.matches("[A-Za-z0-9]{8,72}")) {
      throw new IllegalStateException(
          "SHAREMECCA_ADMIN_NAME（1～50文字）と SHAREMECCA_ADMIN_PASSWORD"
              + "（半角英数字8～72文字）を設定してください。");
    }

    String normalizedName = name.trim();
    if (userRepository.insertAdmin(normalizedName, passwordEncoder.encode(password)) == 0
        && userRepository.findByName(normalizedName)
            .map(user -> !isAdmin(user.getId()))
            .orElse(true)) {
      throw new IllegalStateException("初期管理者に指定したユーザー名はすでに使用されています。");
    }
  }

  // ユーザー管理画面に表示する一覧を取得する。
  public List<AdminUserView> searchAdminUsers(String keyword) {
    return userRepository.findForAdmin(keyword);
  }

  // ユーザーIDが指定されている場合は、DBに保存された管理者権限を確認する。
  public boolean isAdmin(Long userId) {
    return userId != null && userRepository.isAdmin(userId);
  }

  // アカウント情報を更新するメソッド
  public void updateAccount(
      Long userId,
      String newName,
      String currentPassword,
      String newPassword,
      String newPasswordConfirm) {
    if (userId == null)
        throw new IllegalArgumentException("ログイン情報を確認できませんでした。");
    // ユーザー情報を取得
    User user = userRepository
            .findById(userId)
            .orElseThrow(() ->
                new IllegalArgumentException("アカウントが見つかりませんでした。"));
    // 現在のパスワードが一致するか確認
    if (currentPassword == null
            || !passwordEncoder.matches(currentPassword, user.getPassword()))
        throw new IllegalArgumentException("現在のパスワードが正しくありません。");
    String normalizedName = newName == null ? "" : newName.trim();
    if (normalizedName.isEmpty() || normalizedName.length() > 50)
        throw new IllegalArgumentException("ユーザー名は1～50文字で入力してください。");
    Optional<User> nameOwner = userRepository.findByName(normalizedName);
    if (nameOwner.isPresent() && !nameOwner.get().getId().equals(userId))
        throw new IllegalArgumentException("そのユーザー名はすでに使用されています。");
    // パスワードの変更がリクエストされているか確認
    boolean passwordChangeRequested =
        (newPassword != null && !newPassword.isEmpty())
            || (newPasswordConfirm != null && !newPasswordConfirm.isEmpty());
    // 新しいパスワードの検証と更新
    if (passwordChangeRequested) {
      if (newPassword == null || !newPassword.matches("[A-Za-z0-9]{8,}"))
          throw new IllegalArgumentException(
              "新しいパスワードは半角英数字8文字以上で入力してください。");
      if (!newPassword.equals(newPasswordConfirm))
          throw new IllegalArgumentException(
              "新しいパスワード（確認用）は同じ文字列を入力してください。");
      user.setPassword(passwordEncoder.encode(newPassword));
    }
    // ユーザー名の更新
    user.setName(normalizedName);
    // ユーザー情報を保存
    try {
      userRepository.save(user);
    } catch (DataIntegrityViolationException e) {
      throw new IllegalArgumentException(
          "アカウント情報を更新できませんでした。ユーザー名を確認してください。");
    }
  }
}