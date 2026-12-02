package com.muscat.Collabus.Workspace.event;

/**
 * 워크스페이스의 Task · Todo 가 바뀌었다는 이벤트
 */
public record BoardChangedEvent(Long workspaceId) {

}
