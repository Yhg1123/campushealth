-- Preserve the original synthetic partner record while keeping it outside the campus department directory.
UPDATE hospitals SET service_kind='external'
 WHERE id='H003' AND name='大学城健康服务站';
