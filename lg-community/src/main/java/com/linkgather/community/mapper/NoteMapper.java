package com.linkgather.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.linkgather.community.entity.Note;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface NoteMapper extends BaseMapper<Note> {

    @Update("UPDATE t_note SET view_count = view_count + 1 WHERE id = #{id}")
    int incrView(@Param("id") Long id);

    @Update("UPDATE t_note SET like_count = GREATEST(like_count + #{delta}, 0) WHERE id = #{id}")
    int incrLike(@Param("id") Long id, @Param("delta") int delta);

    @Update("UPDATE t_note SET favorite_count = GREATEST(favorite_count + #{delta}, 0) WHERE id = #{id}")
    int incrFavorite(@Param("id") Long id, @Param("delta") int delta);

    @Update("UPDATE t_note SET comment_count = comment_count + 1 WHERE id = #{id}")
    int incrComment(@Param("id") Long id);
}
