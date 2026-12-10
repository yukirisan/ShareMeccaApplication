package com.example.ShareMecca.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/** 実験用Model ユーザーのデータを一時的に保持 */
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
  public Long getId() {
    return id;
  }

  public String getName() {
    return name;
  }

  public String getPassword() {
    return password;
  }

  // Setter
  public void setId(Long id) {
    this.id = id;
  }

  public void setName(String name) {
    this.name = name;
  }

  public void setPassword(String password) {
    this.password = password;
  }
}
