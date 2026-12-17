package org.alliances.api;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import java.sql.Statement;

final class SqlIds {
    private SqlIds() {}
    static long insert(JdbcTemplate db,String sql,Object... values){
        var key=new GeneratedKeyHolder();
        db.update(connection->{var statement=connection.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS);for(int i=0;i<values.length;i++)statement.setObject(i+1,values[i]);return statement;},key);
        Number value=key.getKey();if(value==null)throw new IllegalStateException("Database did not return a new record id.");return value.longValue();
    }
}
