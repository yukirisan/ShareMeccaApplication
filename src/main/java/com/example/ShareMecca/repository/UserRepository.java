package com.example.ShareMecca.repository;

import com.example.ShareMecca.dto.AdminUserView;
import com.example.ShareMecca.model.User;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jdbc.repository.query.Modifying;
import org.springframework.data.jdbc.repository.query.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.repository.CrudRepository;

/**
 * ユーザー情報を操作するためのリポジトリインターフェース
 */
public interface UserRepository extends CrudRepository<User, Long> {
  boolean existsByName(String name);
  Optional<User> findByName(String name);

  // ユーザー名で絞り込み、聖地を投稿していないユーザーも含めて投稿数を取得する。
  @Query("""
      SELECT u.name, u.is_admin AS admin, COUNT(sp.id) AS place_count
      FROM users u
      LEFT JOIN sacred_places sp ON sp.user_id = u.id
      WHERE strpos(lower(u.name), lower(:keyword)) > 0
      GROUP BY u.id, u.name, u.is_admin
      ORDER BY lower(u.name), u.id
      """)
  List<AdminUserView> findForAdmin(@Param("keyword") String keyword);

  // 指定されたIDのユーザーが存在し、管理者フラグが有効かを確認する。
  @Query("SELECT EXISTS (SELECT 1 FROM users WHERE id = :id AND is_admin)")
  boolean isAdmin(@Param("id") Long id);

  // 管理者権限付きでユーザーを登録する。
  // 同名のユーザーがいる場合は登録をスキップし、0件を返す。
  @Modifying
  @Query("""
      INSERT INTO users (name, password, is_admin)
      VALUES (:name, :password, TRUE)
      ON CONFLICT (name) DO NOTHING
      """)
  int insertAdmin(@Param("name") String name, @Param("password") String password);
}