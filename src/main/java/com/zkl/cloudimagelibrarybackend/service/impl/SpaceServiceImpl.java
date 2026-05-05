package com.zkl.cloudimagelibrarybackend.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.util.ObjUtil;
import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.zkl.cloudimagelibrarybackend.constant.SpaceConstant;
import com.zkl.cloudimagelibrarybackend.exception.BusinessException;
import com.zkl.cloudimagelibrarybackend.exception.ErrorCode;
import com.zkl.cloudimagelibrarybackend.exception.ThrowUtils;
import com.zkl.cloudimagelibrarybackend.model.dto.space.SpaceAddRequest;
import com.zkl.cloudimagelibrarybackend.model.dto.space.SpaceQueryRequest;
import com.zkl.cloudimagelibrarybackend.model.entity.Picture;
import com.zkl.cloudimagelibrarybackend.model.entity.Space;
import com.zkl.cloudimagelibrarybackend.model.entity.User;
import com.zkl.cloudimagelibrarybackend.model.enums.SpaceLevelEnum;
import com.zkl.cloudimagelibrarybackend.model.vo.PictureVO;
import com.zkl.cloudimagelibrarybackend.model.vo.SpaceVO;
import com.zkl.cloudimagelibrarybackend.model.vo.UserVO;
import com.zkl.cloudimagelibrarybackend.service.SpaceService;
import com.zkl.cloudimagelibrarybackend.mapper.SpaceMapper;
import com.zkl.cloudimagelibrarybackend.service.UserService;
import org.apache.ibatis.transaction.Transaction;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletRequest;
import java.util.*;
import java.util.stream.Collectors;

/**
 * @author pc
 * @description 针对表【space(空间)】的数据库操作Service实现
 * @createDate 2026-05-01 17:37:36
 */
@Service
public class SpaceServiceImpl extends ServiceImpl<SpaceMapper, Space>
        implements SpaceService {

    @Resource
    private UserService userService;
    @Resource
    private TransactionTemplate transactionTemplate;

    /**
     * 创建空间
     *
     * @param spaceAddRequest
     * @param loginUser
     * @return
     */
    @Override
    public long addSpace(SpaceAddRequest spaceAddRequest, User loginUser) {
        // 1.填充参数默认值
        // 转换实体类和 DTO
        Space space = new Space();
        BeanUtil.copyProperties(spaceAddRequest, space);
        if (StrUtil.isBlank(spaceAddRequest.getSpaceName())){
            space.setSpaceName("默认空间");
        }
        if(spaceAddRequest.getSpaceLevel() == null){
            space.setSpaceLevel(SpaceLevelEnum.COMMON.getValue());
        }
        // 填充容量和大小
        this.fillSpaceBySpaceLevel(space);
        // 2.校验参数
        this.validSpace(space, true);
        // 3.校验权限，非管理员只能创建普通级别的空间
        Long userId = loginUser.getId();
        space.setUserId(userId);
        // 创建空间不是普通等级且用户不是管理员
        if(SpaceLevelEnum.COMMON.getValue() != spaceAddRequest.getSpaceLevel() && !userService.isAdmin(loginUser)){
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR,"无权限创建指定级别的空间");
        }
        // 4.控制同一用户只能创建一个私有空间
        // 锁(外层) → 开启事务 → 查询 → 创建 → 提交事务 → 释放锁
        // 同一时间只允许一个线程为该用户创建空间，解决并发请求导致的重复创建问题
        // .intern()：去常量池拿同一个对象
        String lock = String.valueOf(userId).intern();
        synchronized (lock){
            // 编程式事务：包裹创建空间逻辑，保证原子性（任何一步失败，全部回滚，不会出现脏数据）
            Long newSpaceId = transactionTemplate.execute(status -> {
                // 判断是否已有空间
                boolean exists = this.lambdaQuery()
                        .eq(Space::getUserId, userId)
                        .exists();
                // 如果已有空间，就不能再创建
                ThrowUtils.throwIf(exists, ErrorCode.OPERATION_ERROR, "每个用户仅能有一个私有空间");
                // 创建
                boolean result = this.save(space);
                ThrowUtils.throwIf(!result, ErrorCode.OPERATION_ERROR, "保存空间到数据库失败");
                // 返回新空间 id
                return space.getId();
            });
            // 事务执行失败返回-1，成功返回ID
            return Optional.ofNullable(newSpaceId).orElse(-1L);
        }
    }

    @Override
    public void validSpace(Space space, boolean add) {
        ThrowUtils.throwIf(space == null, ErrorCode.PARAMS_ERROR);
        // 从对象中取值
        String spaceName = space.getSpaceName();
        Integer spaceLevel = space.getSpaceLevel();
        SpaceLevelEnum spaceLevelEnum = SpaceLevelEnum.getEnumByValue(spaceLevel);
        // 创建时校验
        if (add) {
            if (StrUtil.isBlank(spaceName)) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "空间名称不能为空");
            }
            if (spaceLevel == null) {
                throw new BusinessException(ErrorCode.PARAMS_ERROR, "空间级别不能为空");
            }
        }
        // 修改数据时，空间名称进行校验
        if (StrUtil.isNotBlank(spaceName) && spaceName.length() > 30) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "空间名称过长");
        }
        // 修改数据时，空间级别进行校验
        if (spaceLevel != null && spaceLevelEnum == null) {
            throw new BusinessException(ErrorCode.PARAMS_ERROR, "空间级别不存在");
        }

    }

    @Override
    public SpaceVO getSpaceVO(Space space, HttpServletRequest request) {
        // 对象转封装类
        SpaceVO spaceVO = SpaceVO.objToVo(space);
        // 默认空间类型（后续团队空间可在此处补充判定逻辑）
        spaceVO.setSpaceType(SpaceConstant.SPACE_TYPE_PRIVATE);
        // 关联查询用户信息
        Long userId = space.getUserId();
        if (userId != null && userId > 0) {
            User user = userService.getById(userId);
            UserVO userVO = userService.getUserVO(user);
            spaceVO.setUser(userVO);
        }
        // 填充当前登录用户的权限列表
        User loginUser = null;
        try {
            loginUser = userService.getLoginUser(request);
        } catch (Exception e) {
            // 未登录时返回空权限列表
        }
        spaceVO.setPermissionList(buildPermissionList(space, loginUser));
        return spaceVO;
    }

    private List<String> buildPermissionList(Space space, User loginUser) {
        if (space == null || loginUser == null) {
            return Collections.emptyList();
        }
        boolean isOwner = Objects.equals(space.getUserId(), loginUser.getId());
        if (isOwner || userService.isAdmin(loginUser)) {
            return Arrays.asList(
                    SpaceConstant.PERMISSION_SPACE_USER_MANAGE,
                    SpaceConstant.PERMISSION_PICTURE_VIEW,
                    SpaceConstant.PERMISSION_PICTURE_UPLOAD,
                    SpaceConstant.PERMISSION_PICTURE_EDIT,
                    SpaceConstant.PERMISSION_PICTURE_DELETE
            );
        }
        return Collections.singletonList(SpaceConstant.PERMISSION_PICTURE_VIEW);
    }

    @Override
    public Page<SpaceVO> getSpaceVOPage(Page<Space> spacePage, HttpServletRequest request) {
        List<Space> spaceList = spacePage.getRecords();
        Page<SpaceVO> spaceVOPage = new Page<>(spacePage.getCurrent(), spacePage.getSize(), spacePage.getTotal());
        if (CollUtil.isEmpty(spaceList)) {
            return spaceVOPage;
        }
        // 对象列表 => 封装对象列表
        List<SpaceVO> spaceVOList = spaceList.stream().map(SpaceVO::objToVo).collect(Collectors.toList());
        // 获取登录用户（用于权限填充）
        User loginUser = null;
        try {
            loginUser = userService.getLoginUser(request);
        } catch (Exception e) {
            // 未登录时忽略权限填充
        }
        // 1.关联查询用户信息
        Set<Long> userIdSet = spaceList.stream().map(Space::getUserId).collect(Collectors.toSet());
        Map<Long, List<User>> userIdUserListMap = userService.listByIds(userIdSet).stream().collect(Collectors.groupingBy(User::getId));
        // 填充信息
        User finalLoginUser = loginUser;
        spaceVOList.forEach(spaceVO -> {
            Long userId = spaceVO.getUserId();
            User user = null;
            if (userIdUserListMap.containsKey(userId)) {
                user = userIdUserListMap.get(userId).get(0);
            }
            spaceVO.setUser(userService.getUserVO(user));
            spaceVO.setSpaceType(SpaceConstant.SPACE_TYPE_PRIVATE);
            spaceVO.setPermissionList(buildPermissionList(SpaceVO.voToObj(spaceVO), finalLoginUser));
        });
        spaceVOPage.setRecords(spaceVOList);
        return spaceVOPage;
    }

    @Override
    public QueryWrapper<Space> getQueryWrapper(SpaceQueryRequest spaceQueryRequest) {
        QueryWrapper<Space> queryWrapper = new QueryWrapper<>();
        if (spaceQueryRequest == null) {
            return queryWrapper;
        }
        // 从对象中取值 spaceQueryRequest.allget
        Long id = spaceQueryRequest.getId();
        Long userId = spaceQueryRequest.getUserId();
        String spaceName = spaceQueryRequest.getSpaceName();
        Integer spaceLevel = spaceQueryRequest.getSpaceLevel();
        String sortField = spaceQueryRequest.getSortField();
        String sortOrder = spaceQueryRequest.getSortOrder();
        // 拼接查询条件
        queryWrapper.eq(ObjUtil.isNotEmpty(id), "id", id);
        queryWrapper.eq(ObjUtil.isNotEmpty(userId), "userId", userId);
        queryWrapper.eq(ObjUtil.isNotEmpty(spaceLevel), "spaceLevel", spaceLevel);
        queryWrapper.like(StrUtil.isNotBlank(spaceName), "spaceName", spaceName);
        // 排序
        queryWrapper.orderBy(StrUtil.isNotEmpty(sortField), sortOrder.equals("ascend"), sortField);
        return queryWrapper;
    }

    @Override
    public void fillSpaceBySpaceLevel(Space space) {
        // 根据空间级别，自动填充限额
        SpaceLevelEnum spaceLevelEnum = SpaceLevelEnum.getEnumByValue(space.getSpaceLevel());
        if (spaceLevelEnum != null){
            long maxSize = spaceLevelEnum.getMaxSize();
            // 管理员未设置空间大小
            if(space.getMaxSize() == null){
                space.setMaxSize(maxSize);
            }
            long maxCount = spaceLevelEnum.getMaxCount();
            if(space.getMaxCount() == null){
                space.setMaxCount(maxCount);
            }
        }
    }

    @Override
    public void checkSpaceAuth(User loginUser, Space space) {
        // 仅本人或管理员可编辑
        if (!space.getUserId().equals(loginUser.getId()) && !userService.isAdmin(loginUser)) {
            throw new BusinessException(ErrorCode.NO_AUTH_ERROR);
        }
    }
}




