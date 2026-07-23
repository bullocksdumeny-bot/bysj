package com.campusworkflow.form.infrastructure;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusworkflow.form.domain.FormVersion;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface FormVersionMapper extends BaseMapper<FormVersion> {
}

