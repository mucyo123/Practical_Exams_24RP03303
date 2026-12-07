<?php
require_once __DIR__ . '/helpers.php';
setApiHeaders();
requireMethod('POST');

$authUser = requireAuth(['staff_requester', 'print_operator']);
$input = getInputData();

$currentPassword = (string) ($input['current_password'] ?? '');
$newPassword = (string) ($input['new_password'] ?? '');
$confirmPassword = (string) ($input['confirm_password'] ?? '');

if ($currentPassword === '' || $newPassword === '') {
    jsonResponse(false, 'Current password and new password are required.', null, 400);
}

if (strlen($newPassword) < 6) {
    jsonResponse(false, 'New password must be at least 6 characters long.', null, 400);
}

if ($confirmPassword !== '' && $newPassword !== $confirmPassword) {
    jsonResponse(false, 'New password and confirmation do not match.', null, 400);
}

if ($currentPassword === $newPassword) {
    jsonResponse(false, 'New password must be different from your current password.', null, 400);
}

try {
    $pdo = getDbConnection();
    $stmt = $pdo->prepare('SELECT user_id, password_hash FROM USERS WHERE user_id = ? LIMIT 1');
    $stmt->execute([$authUser['user_id']]);
    $row = $stmt->fetch();

    if (!$row || !password_verify($currentPassword, $row['password_hash'])) {
        jsonResponse(false, 'Current password is incorrect.', null, 401);
    }

    $newHash = password_hash($newPassword, PASSWORD_DEFAULT);
    $updateStmt = $pdo->prepare('UPDATE USERS SET password_hash = ? WHERE user_id = ?');
    $updateStmt->execute([$newHash, $authUser['user_id']]);

    jsonResponse(true, 'Password updated successfully.');
} catch (Throwable $e) {
    jsonResponse(false, 'Database error while updating password.', null, 500);
}
