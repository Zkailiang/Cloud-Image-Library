package com.zkl.cloudimagelibrarybackend.model.dto.space;

import lombok.Data;

/**
 * 编辑空间请求
 */
import java.io.Serializable;

@Data
public class SpaceEditRequest implements Serializable {

    /**
     * 空间 id
     */
    private Long id;

    /**
     * 空间名称
     */
    private String spaceName;

    private static final long serialVersionUID = 1L;
}
