package com.campusworkflow.form.infrastructure;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusworkflow.form.domain.FormFile;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface FormFileMapper extends BaseMapper<FormFile> {
}
