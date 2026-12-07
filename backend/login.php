<?php
require_once __DIR__ . '/helpers.php';
setApiHeaders();
requireMethod('POST');

$input = getInputData();
$username = trim((string) ($input['username'] ?? ''));
$password = (string) ($input['password'] ?? '');

if ($username === '' || $password === '') {
    jsonResponse(false, 'Username and password are required.', null, 400);
}

try {
    $pdo = getDbConnection();
    $stmt = $pdo->prepare(
        'SELECT user_id, full_name, username, password_hash, role FROM USERS WHERE username = ? LIMIT 1'
    );
    $stmt->execute([$username]);
    $user = $stmt->fetch();
} catch (Throwable $e) {
    jsonResponse(false, 'Database error while verifying credentials.', null, 500);
}

if (!$user || !password_verify($password, $user['password_hash'])) {
    jsonResponse(false, 'Invalid username or password.', null, 401);
}

$token = createAuthToken($user);

jsonResponse(true, 'Sign in successful.', [
    'token' => $token,
    'user'  => [
        'user_id'   => (int) $user['user_id'],
        'full_name' => $user['full_name'],
        'username'  => $user['username'],
        'role'      => $user['role'],
    ],
]);
