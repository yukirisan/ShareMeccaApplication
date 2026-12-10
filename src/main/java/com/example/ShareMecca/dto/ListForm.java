package com.example.ShareMecca.dto;

import java.util.ArrayList;
import java.util.List;

public class ListForm {
  private String title = "";
  private String comment = "";
  private List<Long> sacredPlaceIds = new ArrayList<>();

  public String getTitle() {
    return title;
  }

  public void setTitle(String value) {
    title = value;
  }

  public String getComment() {
    return comment;
  }

  public void setComment(String value) {
    comment = value;
  }

  public List<Long> getSacredPlaceIds() {
    return sacredPlaceIds;
  }

  public void setSacredPlaceIds(List<Long> value) {
    sacredPlaceIds = value;
  }
}
