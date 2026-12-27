package tech.arqyon.hireflow.search;

import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import tech.arqyon.hireflow.search.SearchDtos.CompanyItem;
import tech.arqyon.hireflow.search.SearchDtos.JobItem;
import tech.arqyon.hireflow.search.SearchDtos.PersonItem;
import tech.arqyon.hireflow.search.SearchDtos.PostItem;

/**
 * Plain SQL search. Visibility and block rules live inside every
 * query, never as an after-filter: people are public profiles only,
 * jobs are open and unexpired, posts respect audience, and a block
 * in either direction always excludes the other person.
 */
@Repository
public class SearchRepository {

    static final String PEOPLE_SQL = """
        select p.id, p.slug::text as slug, p.full_name,
               p.headline, p.location, p.avatar_path
        from profiles p
        where p.deleted_at is null and p.is_public
          and not exists (select 1 from blocks b
              where (b.blocker_id = ? and b.blocked_id = p.id)
                 or (b.blocker_id = p.id and b.blocked_id = ?))
          and (p.full_name ilike ? escape '\\'
               or p.headline ilike ? escape '\\'
               or p.location ilike ? escape '\\'
               or exists (select 1 from profile_skills ps
                   join skills s on s.id = ps.skill_id
                   where ps.profile_id = p.id
                     and s.name::text ilike ? escape '\\'))
        order by case when lower(p.full_name) = lower(?) then 0
                      when p.full_name ilike ? escape '\\' then 1
                      else 2 end,
                 p.full_name
        limit ? offset ?
        """;

    static final String JOBS_SQL = """
        select j.id, j.title, c.name as company_name, j.location,
               j.workplace, j.job_type, j.published_at, j.expires_at
        from jobs j
        left join companies c
          on c.id = j.company_id and c.deleted_at is null
        where j.status = 'open'
          and (j.expires_at is null or j.expires_at > now())
          and (j.title ilike ? escape '\\'
               or j.description ilike ? escape '\\'
               or j.location ilike ? escape '\\'
               or c.name ilike ? escape '\\')
        order by case when lower(j.title) = lower(?) then 0
                      when j.title ilike ? escape '\\' then 1
                      else 2 end,
                 j.published_at desc nulls last
        limit ? offset ?
        """;

    static final String COMPANIES_SQL = """
        select id, slug::text as slug, name, tagline, industry,
               logo_path
        from companies
        where deleted_at is null
          and (name ilike ? escape '\\'
               or tagline ilike ? escape '\\'
               or industry ilike ? escape '\\'
               or headquarters ilike ? escape '\\')
        order by case when lower(name) = lower(?) then 0
                      when name ilike ? escape '\\' then 1
                      else 2 end,
                 name
        limit ? offset ?
        """;

    static final String POSTS_SQL = """
        select po.id, po.author_id, p.full_name as author_name,
               po.body, po.audience, po.created_at,
               po.reaction_count, po.comment_count
        from posts po
        join profiles p on p.id = po.author_id
        where po.deleted_at is null
          and p.deleted_at is null
          and po.body ilike ? escape '\\'
          and not exists (select 1 from blocks b
              where (b.blocker_id = ? and b.blocked_id = po.author_id)
                 or (b.blocker_id = po.author_id
                     and b.blocked_id = ?))
          and (po.audience = 'public' or po.author_id = ?
               or exists (select 1 from connections cn
                   where cn.status = 'accepted'
                     and ((cn.requester_id = ?
                           and cn.addressee_id = po.author_id)
                       or (cn.requester_id = po.author_id
                           and cn.addressee_id = ?))))
        order by po.created_at desc, po.id desc
        limit ? offset ?
        """;

    private final JdbcTemplate jdbc;

    public SearchRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<PersonItem> people(UUID me, String q, int limit,
                                   int offset) {
        String pattern = contains(q);
        return jdbc.query(PEOPLE_SQL, (rs, row) -> new PersonItem(
            rs.getObject("id", UUID.class), rs.getString("slug"),
            rs.getString("full_name"), rs.getString("headline"),
            rs.getString("location"), rs.getString("avatar_path")),
            me, me, pattern, pattern, pattern, pattern, q,
            startsWith(q), limit, offset);
    }

    public List<JobItem> jobs(String q, int limit, int offset) {
        String pattern = contains(q);
        return jdbc.query(JOBS_SQL, (rs, row) -> new JobItem(
            rs.getObject("id", UUID.class), rs.getString("title"),
            rs.getString("company_name"), rs.getString("location"),
            rs.getString("workplace"), rs.getString("job_type"),
            instant(rs.getTimestamp("published_at")),
            instant(rs.getTimestamp("expires_at"))),
            pattern, pattern, pattern, pattern, q, startsWith(q),
            limit, offset);
    }

    public List<CompanyItem> companies(String q, int limit,
                                       int offset) {
        String pattern = contains(q);
        return jdbc.query(COMPANIES_SQL, (rs, row) -> new CompanyItem(
            rs.getObject("id", UUID.class), rs.getString("slug"),
            rs.getString("name"), rs.getString("tagline"),
            rs.getString("industry"), rs.getString("logo_path")),
            pattern, pattern, pattern, pattern, q, startsWith(q),
            limit, offset);
    }

    public List<PostItem> posts(UUID me, String q, int limit,
                                int offset) {
        return jdbc.query(POSTS_SQL, (rs, row) -> new PostItem(
            rs.getObject("id", UUID.class),
            rs.getObject("author_id", UUID.class),
            rs.getString("author_name"), rs.getString("body"),
            rs.getString("audience"),
            instant(rs.getTimestamp("created_at")),
            rs.getInt("reaction_count"), rs.getInt("comment_count")),
            contains(q), me, me, me, me, me, limit, offset);
    }

    private static String escape(String q) {
        return q.replace("\\", "\\\\").replace("%", "\\%")
            .replace("_", "\\_");
    }

    private static String contains(String q) {
        return "%" + escape(q) + "%";
    }

    private static String startsWith(String q) {
        return escape(q) + "%";
    }

    private static java.time.Instant instant(Timestamp value) {
        return value == null ? null : value.toInstant();
    }
}
