package com.example.ShareMecca.dto;

import java.util.ArrayList;
import java.util.List;

/**
 * リストのタイトル、コメント、および聖地のIDのリストを保持するためのフォームデータクラス
 */
public class ListForm {
  private String title = "";
  private String comment = "";
  private List<Long> sacredPlaceIds = new ArrayList<>();

  // Getter
  public String getTitle() { return title; }
  public String getComment() { return comment; }
  public List<Long> getSacredPlaceIds() { return sacredPlaceIds; }

  // Setter
  public void setTitle(String value) { title = value; }
  public void setComment(String value) { comment = value; }
  public void setSacredPlaceIds(List<Long> value) { sacredPlaceIds = value; }
}