<?php
require_once __DIR__ . '/helpers.php';
setApiHeaders();
requireMethod('POST');

$operator = requireAuth(['print_operator']);
$input = getInputData();

$fullName = trim((string) ($input['full_name'] ?? ''));
$username = trim((string) ($input['username'] ?? ''));
$password = (string) ($input['password'] ?? '');

if ($fullName === '' || mb_strlen($fullName) < 2 || mb_strlen($fullName) > 100) {
    jsonResponse(false, 'Full name must be between 2 and 100 characters.', null, 400);
}

if (!preg_match('/^[a-zA-Z0-9_.-]{3,50}$/', $username)) {
    jsonResponse(
        false,
        'Username must be 3-50 characters using letters, numbers, dots, hyphens, or underscores.',
        null,
        400
    );
}

if (strlen($password) < 6) {
    jsonResponse(false, 'Password must be at least 6 characters long.', null, 400);
}

try {
    $pdo = getDbConnection();
    $checkStmt = $pdo->prepare('SELECT user_id FROM USERS WHERE username = ? LIMIT 1');
    $checkStmt->execute([$username]);
    if ($checkStmt->fetch()) {
        jsonResponse(false, 'Username is already taken. Choose another username.', null, 409);
    }

    $passwordHash = password_hash($password, PASSWORD_DEFAULT);
    $insertStmt = $pdo->prepare(
        "INSERT INTO USERS (full_name, username, password_hash, role) VALUES (?, ?, ?, 'staff_requester')"
    );
    $insertStmt->execute([$fullName, $username, $passwordHash]);
    $newUserId = (int) $pdo->lastInsertId();

    jsonResponse(true, 'Staff requester account registered successfully.', [
        'user' => [
            'user_id'       => $newUserId,
            'full_name'     => $fullName,
            'username'      => $username,
            'role'          => 'staff_requester',
            'registered_by' => $operator['username'],
        ],
    ], 201);
} catch (Throwable $e) {
    jsonResponse(false, 'Database error while registering staff requester.', null, 500);
}
