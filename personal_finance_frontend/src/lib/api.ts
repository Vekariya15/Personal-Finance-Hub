import axios, { AxiosError } from "axios";

export class ApiError extends Error {
  readonly status: number;
  readonly code?: string;
  readonly title?: string;

  constructor(message: string, status: number, code?: string, title?: string) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = code;
    this.title = title;
  }
}

function readCookie(name: string): string | undefined {
  const match = document.cookie.split("; ").find((row) => row.startsWith(`${name}=`));
  if (!match) {
    return undefined;
  }
  return decodeURIComponent(match.slice(name.length + 1));
}

export const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL ?? "http://localhost:8080/api/v1",
  withCredentials: true,
  headers: { "Content-Type": "application/json" },
});

api.interceptors.request.use((config) => {
  const method = config.method?.toLowerCase();
  if (method && ["post", "put", "patch", "delete"].includes(method)) {
    const token = readCookie("XSRF-TOKEN");
    if (token) {
      config.headers.set("X-XSRF-TOKEN", token);
    }
  }
  return config;
});

api.interceptors.response.use(
  (response) => response,
  (error: AxiosError<{ detail?: string; title?: string; code?: string }>) => {
    const status = error.response?.status ?? 0;
    const data = error.response?.data;
    const message = data?.detail ?? data?.title ?? error.message ?? "Request failed";
    return Promise.reject(new ApiError(message, status, data?.code, data?.title));
  },
);

export type UserDto = {
  id: string;
  email: string;
  displayName: string;
};

export type LoginPayload = {
  email: string;
  password: string;
};

export type RegisterPayload = {
  email: string;
  password: string;
  displayName: string;
};

export async function fetchCsrf(): Promise<void> {
  await api.get("/auth/csrf");
}

export async function fetchMe(): Promise<UserDto> {
  const { data } = await api.get<UserDto>("/auth/me");
  return data;
}

export async function loginUser(payload: LoginPayload): Promise<UserDto> {
  await fetchCsrf();
  const { data } = await api.post<UserDto>("/auth/login", payload);
  return data;
}

export async function registerUser(payload: RegisterPayload): Promise<UserDto> {
  await fetchCsrf();
  const { data } = await api.post<UserDto>("/auth/register", payload);
  return data;
}

export async function logoutUser(): Promise<void> {
  await fetchCsrf();
  await api.post("/auth/logout");
}
