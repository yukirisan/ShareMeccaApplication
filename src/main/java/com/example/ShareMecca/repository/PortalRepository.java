package com.example.ShareMecca.repository;

import com.example.ShareMecca.dto.*;
import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class PortalRepository {
  private final JdbcTemplate jdbc;

  public PortalRepository(JdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  private static final RowMapper<PlaceView> PLACE =
      (rs, n) ->
          new PlaceView(
              rs.getLong("id"),
              rs.getLong("user_id"),
              rs.getString("user_name"),
              rs.getString("title"),
              rs.getString("comment"),
              rs.getString("external_url"),
              rs.getTimestamp("created_at").toLocalDateTime(),
              rs.getString("photo_url"));
  private static final String PLACE_SELECT =
      """
      SELECT sp.id,sp.user_id,sp.title,sp.comment,sp.external_url,sp.created_at,
          u.name AS user_name,
          (SELECT p.photo_url FROM sacred_place_photos p WHERE p.sacred_place_id=sp.id
              ORDER BY p.display_order,p.id LIMIT 1) AS photo_url
      FROM sacred_places sp JOIN users u ON u.id=sp.user_id
      """;
  private static final RowMapper<ListView> LIST =
      (rs, n) ->
          new ListView(
              rs.getLong("id"),
              rs.getLong("user_id"),
              rs.getString("user_name"),
              rs.getString("title"),
              rs.getString("comment"),
              rs.getTimestamp("updated_at").toLocalDateTime(),
              rs.getInt("place_count"));
  private static final String LIST_SELECT =
      """
      SELECT ls.*, u.name AS user_name,
          (SELECT COUNT(*) FROM list_sacred_places x WHERE x.list_id=ls.id) AS place_count
      FROM lists ls JOIN users u ON u.id=ls.user_id
      """;

  public List<PlaceView> search(String keyword) {
    // strposを使い、%や_もワイルドカードではなく文字として検索する。
    return jdbc.query(
        PLACE_SELECT
            + """
              WHERE strpos(lower(sp.title),lower(?))>0 OR strpos(lower(sp.comment),lower(?))>0
              ORDER BY sp.created_at DESC, sp.id DESC
              """,
        PLACE,
        keyword,
        keyword);
  }

  public List<PlaceView> ownPlaces(Long userId) {
    return jdbc.query(
        PLACE_SELECT + " WHERE sp.user_id=? ORDER BY sp.created_at DESC,sp.id DESC", PLACE, userId);
  }

  public PlaceView place(Long id) {
    return jdbc.queryForObject(PLACE_SELECT + " WHERE sp.id=?", PLACE, id);
  }

  public Long placeOwner(Long id, boolean lock) {
    return jdbc.queryForObject(
        "SELECT user_id FROM sacred_places WHERE id=?" + (lock ? " FOR UPDATE" : ""),
        Long.class,
        id);
  }

  public List<LocationView> allLocations() {
    return jdbc.query(
        "SELECT id,latitude,longitude FROM locations ORDER BY id",
        (rs, n) -> new LocationView(rs.getLong(1), rs.getBigDecimal(2), rs.getBigDecimal(3)));
  }

  public List<LocationView> locations(Long placeId) {
    return jdbc.query(
        """
        SELECT l.id,l.latitude,l.longitude FROM locations l
        JOIN sacred_place_locations x ON x.location_id=l.id
        WHERE x.sacred_place_id=? ORDER BY l.id
        """,
        (rs, n) -> new LocationView(rs.getLong(1), rs.getBigDecimal(2), rs.getBigDecimal(3)),
        placeId);
  }

  public Long upsertLocation(BigDecimal latitude, BigDecimal longitude) {
    return Objects.requireNonNull(
        jdbc.queryForObject(
            """
            INSERT INTO locations(latitude,longitude) VALUES (?,?)
            ON CONFLICT(latitude,longitude) DO UPDATE SET latitude=EXCLUDED.latitude RETURNING id
            """,
            Long.class,
            latitude,
            longitude));
  }

  public Long insertPlace(Long owner, String title, String comment, String url) {
    return Objects.requireNonNull(
        jdbc.queryForObject(
            """
INSERT INTO sacred_places(user_id,title,comment,external_url) VALUES (?,?,?,?) RETURNING id
""",
            Long.class,
            owner,
            title,
            comment,
            url));
  }

  public void updatePlace(Long id, Long owner, String title, String comment, String url) {
    int changed =
        jdbc.update(
            "UPDATE sacred_places SET title=?,comment=?,external_url=?,updated_at=CURRENT_TIMESTAMP"
                + " WHERE id=? AND user_id=?",
            title,
            comment,
            url,
            id,
            owner);
    if (changed != 1) throw new IllegalStateException("投稿を更新できませんでした。");
  }

  public void replaceLocations(Long id, List<Long> ids) {
    jdbc.update("DELETE FROM sacred_place_locations WHERE sacred_place_id=?", id);
    for (Long locationId : ids) {
      jdbc.update(
          "INSERT INTO sacred_place_locations(sacred_place_id,location_id) VALUES (?,?)",
          id,
          locationId);
    }
  }

  public List<PhotoView> photos(Long id) {
    return jdbc.query(
        "SELECT id,photo_url FROM sacred_place_photos WHERE sacred_place_id=? ORDER BY"
            + " display_order",
        (rs, n) -> new PhotoView(rs.getLong(1), rs.getString(2)),
        id);
  }

  public void removePhoto(Long placeId, Long photoId) {
    jdbc.update(
        "DELETE FROM sacred_place_photos WHERE sacred_place_id=? AND id=?", placeId, photoId);
  }

  public void addPhotos(Long placeId, List<String> urls) {
    Integer start =
        jdbc.queryForObject(
            "SELECT COALESCE(MAX(display_order),-1)+1 FROM sacred_place_photos WHERE"
                + " sacred_place_id=?",
            Integer.class,
            placeId);
    int order = start == null ? 0 : start;
    for (String url : urls)
      jdbc.update(
          "INSERT INTO sacred_place_photos(sacred_place_id,photo_url,display_order) VALUES"
              + " (?,?,?)",
          placeId,
          url,
          order++);
  }

  public List<PlaceView> homePlaces() {
    List<PlaceView> featured =
        jdbc.query(
            PLACE_SELECT
                + " JOIN homepage_featured_places h ON h.sacred_place_id=sp.id ORDER BY"
                + " h.display_order",
            PLACE);
    return featured.isEmpty() ? search("") : featured;
  }

  public void deletePlace(Long id, Long owner) {
    jdbc.update("DELETE FROM sacred_places WHERE id=? AND user_id=?", id, owner);
  }

  public List<ListView> ownLists(Long userId) {
    return jdbc.query(
        LIST_SELECT + " WHERE ls.user_id=? ORDER BY ls.updated_at DESC,ls.id DESC", LIST, userId);
  }

  public ListView list(Long id) {
    return jdbc.queryForObject(LIST_SELECT + " WHERE ls.id=?", LIST, id);
  }

  public Long listOwner(Long id, boolean lock) {
    return jdbc.queryForObject(
        "SELECT user_id FROM lists WHERE id=?" + (lock ? " FOR UPDATE" : ""), Long.class, id);
  }

  public List<PlaceView> listPlaces(Long id) {
    return jdbc.query(
        PLACE_SELECT
            + " JOIN list_sacred_places x ON x.sacred_place_id=sp.id WHERE x.list_id=? ORDER BY"
            + " x.display_order",
        PLACE,
        id);
  }

  public Long insertList(Long owner, String title, String comment) {
    return Objects.requireNonNull(
        jdbc.queryForObject(
            "INSERT INTO lists(user_id,title,comment) VALUES (?,?,?) RETURNING id",
            Long.class,
            owner,
            title,
            comment));
  }

  public void updateList(Long id, Long owner, String title, String comment) {
    int changed =
        jdbc.update(
            "UPDATE lists SET title=?,comment=?,updated_at=CURRENT_TIMESTAMP WHERE id=? AND"
                + " user_id=?",
            title,
            comment,
            id,
            owner);
    if (changed != 1) throw new IllegalStateException("リストを更新できませんでした。");
  }

  public void replaceMembers(Long id, List<Long> members) {
    jdbc.update("DELETE FROM list_sacred_places WHERE list_id=?", id);
    for (int i = 0; i < members.size(); i++)
      jdbc.update(
          "INSERT INTO list_sacred_places(list_id,sacred_place_id,display_order) VALUES (?,?,?)",
          id,
          members.get(i),
          i);
  }

  public void deleteList(Long id, Long owner) {
    jdbc.update("DELETE FROM lists WHERE id=? AND user_id=?", id, owner);
  }
}
