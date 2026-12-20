package model;

import dao.UserDAO;

/**
 * ログイン判定ロジック。
 *
 * ユーザーマスタのuserid/nameとPINを確認し、認証成功時は権限情報を含むUserを返す。
 */
public class LoginLogic {
	/**
	 * ログイン情報が認証条件を満たすか判定する。
	 *
	 * @param user Login Servletで生成したログインユーザー情報
	 * @return 認証成功時true、失敗時false
	 */
	public boolean execute(User user) {
		return authenticate(user) != null;
	}

	/**
	 * ログイン情報をユーザーマスタと照合し、権限付きログインユーザーを返す。
	 *
	 * @param user Login Servletで生成したログインユーザー情報
	 * @return 認証成功時はauthorityを含むUser、失敗時はnull
	 */
	public User authenticate(User user) {
		// ユーザー情報またはパスワードが未設定の場合は認証失敗として扱い、NullPointerExceptionを防止する。
		if (user == null || user.getName() == null || user.getPass() == null) {
			return null;
		}

		UserInfo userinfo = new UserDAO().findLoginUser(user.getName(), user.getPass());
		if (userinfo == null) {
			return null;
		}

		// sessionに保存するUserへ権限を持たせ、JSP側で管理者表示制御に使用する。
		return new User(userinfo.getName(), user.getPass(), userinfo.getAuthority());
	}
}
