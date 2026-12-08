// Textes de confirmation des suppressions (onclick="return confirm(...)" des vues admin).
export const DELETE_SESSION_CONFIRM =
  'Permanently delete this session and all its questions, answers and feedback?';

export const deleteUserConfirm = (name: string) =>
  `Permanently delete user ${name}? This will not delete their sessions.`;
