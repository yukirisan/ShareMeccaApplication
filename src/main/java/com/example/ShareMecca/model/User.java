package com.example.ShareMecca.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * ユーザー情報を表すエンティティです。ユーザーのID、名前、パスワードを保持
 */
@Table("users")
public class User {

  @Id private Long id;

  private String name;
  private String password;

  public User() {}

  public User(String name, String password) {
    this.name = name;
    this.password = password;
  }

  // Getter
  public Long getId() { return id; }
  public String getName() { return name; }
  public String getPassword() { return password; }

  // Setter
  public void setId(Long id) { this.id = id; }
  public void setName(String name) { this.name = name; }
  public void setPassword(String password) { this.password = password; }
}