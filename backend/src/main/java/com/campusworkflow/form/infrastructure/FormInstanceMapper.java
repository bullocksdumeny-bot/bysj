package com.campusworkflow.form.infrastructure;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusworkflow.form.domain.FormInstance;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface FormInstanceMapper extends BaseMapper<FormInstance> {
}

