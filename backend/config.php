<?php

define('DB_HOST', getenv('PRINT_DB_HOST') ?: 'fdb1028.awardspace.net');
define('DB_PORT', getenv('PRINT_DB_PORT') ?: '3306');
define('DB_NAME', getenv('PRINT_DB_NAME') ?: '4805708_campus');
define('DB_USER', getenv('PRINT_DB_USER') ?: '4805708_campus');
define('DB_PASS', getenv('PRINT_DB_PASS') ?: 'Mucyo123???');

define('API_TOKEN_SECRET', getenv('PRINT_API_SECRET') ?: 'CampusPrintCentre_24RP03303_SecretKey_2026');
define('API_TOKEN_TTL_SECONDS', 86400);

define('UPLOAD_DIR', __DIR__ . DIRECTORY_SEPARATOR . 'uploads');
define('MAX_PDF_SIZE_BYTES', 10 * 1024 * 1024);

function getDbConnection(): PDO
{
    static $pdo = null;
    if ($pdo !== null) {
        return $pdo;
    }

    $dsn = sprintf(
        'mysql:host=%s;port=%s;dbname=%s;charset=utf8mb4',
        DB_HOST,
        DB_PORT,
        DB_NAME
    );

    $options = [
        PDO::ATTR_ERRMODE            => PDO::ERRMODE_EXCEPTION,
        PDO::ATTR_DEFAULT_FETCH_MODE => PDO::FETCH_ASSOC,
        PDO::ATTR_EMULATE_PREPARES   => false,
        PDO::ATTR_TIMEOUT            => 5,
    ];

    $pdo = new PDO($dsn, DB_USER, DB_PASS, $options);
    return $pdo;
}
