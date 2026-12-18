package com.yaowutech.warehouse.common;

import com.yaowutech.helix.sdk.useraccess.extension.PermissionDefinition;
import com.yaowutech.helix.sdk.useraccess.extension.PermissionDefinitionProvider;
import java.util.Arrays;
import java.util.List;
import org.springframework.stereotype.Component;

/** 将仓库管理能力注册到用户权限 SDK。 */
@Component
public class WarehousePermissionDefinitionProvider implements PermissionDefinitionProvider {
    /** 按声明顺序注册菜单和操作权限。 */
    @Override
    public List<PermissionDefinition> getDefinitions() {
        return Arrays.stream(PermissionCapability.values())
                .map(item -> new PermissionDefinition(item.getCode(), item.getName(), item.getType(),
                        item.getPermissionCodes()))
                .toList();
    }
}
