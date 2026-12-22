import { request } from './client'

export interface User {
  id: string
  login_id: string
  display_name: string
}

export const signup = (login_id: string, password: string, display_name: string) =>
  request<User>('POST', '/api/auth/signup', { login_id, password, display_name })

export const login = (login_id: string, password: string) =>
  request<User>('POST', '/api/auth/login', { login_id, password })

export const logout = () => request<void>('POST', '/api/auth/logout')

export const me = () => request<User>('GET', '/api/me')
